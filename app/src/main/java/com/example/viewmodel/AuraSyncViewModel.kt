package com.example.viewmodel

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioPlaybackEngine
import com.example.audio.DriftCheckEngine
import com.example.audio.NowPlayingBridge
import com.example.bluetooth.BluetoothShizukuManager
import com.example.data.SyncPreferences
import com.example.model.AppTab
import com.example.model.CheckHealth
import com.example.model.DriftCheckConfig
import com.example.model.DriftCheckEvent
import com.example.model.EngineMode
import com.example.model.MainUiState
import com.example.model.MeshRole
import com.example.model.NowPlayingTrack
import com.example.model.SpeakerEndpoint
import com.example.model.SpeakerTransport
import com.example.model.SyncMode
import com.example.model.ToneFrequencyMode
import com.example.network.WifiSyncEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class AuraSyncViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs = SyncPreferences(appContext)
    private val audioEngine = AudioPlaybackEngine(appContext, viewModelScope)
    private val driftEngine = DriftCheckEngine(appContext)
    private val btShizukuManager = BluetoothShizukuManager(appContext)

    private val wifiEngine = WifiSyncEngine(
        context = appContext,
        scope = viewModelScope,
        onReceiverAudioPacket = { pcm, count ->
            audioEngine.feedReceiverPcm(pcm, count)
        },
        onReceiverControlCommand = { volume, muted, delayMs, ducking, pingMode ->
            handleIncomingHostCommand(volume, muted, delayMs, ducking, pingMode)
        }
    )

    private val localSpeakerId = "local_host"
    private val localDeviceName =
        "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"

    private val initialDriftConfig = prefs.driftConfig
    private val _uiState = MutableStateFlow(
        MainUiState(
            engineMode = prefs.engineMode,
            syncMode = prefs.syncMode,
            groupVolume = prefs.groupVolume,
            driftConfig = initialDriftConfig,
            secondsUntilNextCheck = initialDriftConfig.intervalMinutes * 60,
            wifiSpeakers = listOf(createLocalSpeaker()),
            track = NowPlayingTrack(
                title = "Aurora Reference Loop",
                artist = "Built-in PCM Sync Deck",
                album = "AuraSync Host Audio",
                sourceApp = "Local Deck",
                isReferenceLoop = true
            )
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var countdownJob: Job? = null
    private var bannerJob: Job? = null
    private var nextEventId = 1L

    init {
        audioEngine.onPcmChunkProduced = { samples, count ->
            wifiEngine.broadcastAudioChunk(samples, count)
        }
        applyLocalSpeakerGain()
        audioEngine.setDelayMs(prefs.getSpeakerOffsetMs(localSpeakerId))

        btShizukuManager.register()
        wifiEngine.startDiscoveryListener()
        refreshPermissions()

        observeStreams()
        startDriftCountdownLoop()
    }

    private fun createLocalSpeaker(): SpeakerEndpoint {
        val savedVol = prefs.getSpeakerVolume(localSpeakerId, 85)
        val savedOffset = prefs.getSpeakerOffsetMs(localSpeakerId)
        return SpeakerEndpoint(
            id = localSpeakerId,
            name = "$localDeviceName (Local)",
            address = wifiEngine.localIp.value,
            transport = SpeakerTransport.LOCAL_HOST,
            isConnected = true,
            volume = savedVol,
            preDuckVolume = savedVol,
            latencyOffsetMs = savedOffset,
            lastCheckHealth = CheckHealth.UNMEASURED,
            lastCheckNote = if (savedOffset > 0) "Saved offset ${savedOffset} ms" else "Primary clock reference"
        )
    }

    private fun observeStreams() {
        viewModelScope.launch {
            NowPlayingBridge.snapshot.collect { snap ->
                if (snap != null) {
                    val appName = NowPlayingBridge.friendlyAppName(appContext, snap.packageName)
                    _uiState.update { state ->
                        if (audioEngine.isPlaying.value) state
                        else state.copy(
                            track = NowPlayingTrack(
                                title = snap.title,
                                artist = snap.artist,
                                album = snap.album,
                                sourceApp = appName,
                                isPlaying = snap.isPlaying,
                                durationMs = snap.durationMs,
                                positionMs = snap.positionMs,
                                artwork = snap.artwork,
                                isExternalSession = true
                            )
                        )
                    }
                }
            }
        }

        viewModelScope.launch {
            audioEngine.isPlaying.collect { playing ->
                _uiState.update { state ->
                    if (!state.track.isExternalSession) {
                        state.copy(track = state.track.copy(isPlaying = playing))
                    } else state
                }
            }
        }

        viewModelScope.launch {
            audioEngine.positionMs.collect { pos ->
                _uiState.update { state ->
                    if (!state.track.isExternalSession) {
                        state.copy(track = state.track.copy(positionMs = pos))
                    } else state
                }
            }
        }

        viewModelScope.launch {
            audioEngine.durationMs.collect { dur ->
                _uiState.update { state ->
                    if (!state.track.isExternalSession) {
                        state.copy(track = state.track.copy(durationMs = dur))
                    } else state
                }
            }
        }

        viewModelScope.launch {
            audioEngine.waveformLevels.collect { levels ->
                _uiState.update { it.copy(liveWaveformLevels = levels) }
            }
        }

        viewModelScope.launch {
            wifiEngine.localIp.collect { ip ->
                _uiState.update { state ->
                    val updatedLocal = state.wifiSpeakers.map { sp ->
                        if (sp.id == localSpeakerId) sp.copy(address = ip) else sp
                    }
                    state.copy(localIpAddress = ip, wifiSpeakers = updatedLocal)
                }
            }
        }

        viewModelScope.launch {
            wifiEngine.serverRunning.collect { running ->
                _uiState.update { it.copy(wifiServerRunning = running) }
            }
        }

        viewModelScope.launch {
            wifiEngine.connectedHost.collect { host ->
                _uiState.update { it.copy(connectedToHost = host) }
                if (host != null) {
                    audioEngine.startReceiverOutput()
                } else {
                    audioEngine.stopReceiverOutput()
                }
            }
        }

        viewModelScope.launch {
            wifiEngine.statusMessage.collect { msg ->
                _uiState.update { it.copy(meshStatusMessage = msg) }
            }
        }

        viewModelScope.launch {
            wifiEngine.discoveredHosts.collect { hosts ->
                _uiState.update { it.copy(discoveredHosts = hosts) }
            }
        }

        viewModelScope.launch {
            wifiEngine.connectedReceivers.collect { remotes ->
                _uiState.update { state ->
                    val existingById = state.wifiSpeakers.associateBy { it.id }
                    val local = existingById[localSpeakerId] ?: createLocalSpeaker()
                    val mergedRemotes = remotes.map { remote ->
                        val prev = existingById[remote.id]
                        if (prev != null) {
                            remote.copy(
                                volume = prev.volume,
                                isMuted = prev.isMuted,
                                isDucking = prev.isDucking,
                                preDuckVolume = prev.preDuckVolume,
                                latencyOffsetMs = prev.latencyOffsetMs,
                                measuredDriftMs = prev.measuredDriftMs,
                                lastCheckHealth = prev.lastCheckHealth,
                                lastCheckNote = prev.lastCheckNote
                            )
                        } else {
                            remote.copy(
                                volume = prefs.getSpeakerVolume(remote.id, 80),
                                latencyOffsetMs = prefs.getSpeakerOffsetMs(remote.id)
                            )
                        }
                    }
                    state.copy(wifiSpeakers = listOf(local) + mergedRemotes)
                }
            }
        }

        viewModelScope.launch {
            btShizukuManager.shizukuReport.collect { report ->
                _uiState.update { it.copy(shizukuReport = report) }
            }
        }

        viewModelScope.launch {
            btShizukuManager.bluetoothSpeakers.collect { btList ->
                _uiState.update { it.copy(bluetoothSpeakers = btList) }
            }
        }
    }

    private fun startDriftCountdownLoop() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val state = _uiState.value
                val shouldTick = state.driftConfig.enabled &&
                    state.syncMode == SyncMode.AUTO &&
                    state.track.isPlaying &&
                    !state.isDriftCheckRunning
                if (shouldTick) {
                    val next = (state.secondsUntilNextCheck - 1).coerceAtLeast(0)
                    _uiState.update { it.copy(secondsUntilNextCheck = next) }
                    if (next == 0) {
                        runDriftCheckCycle()
                    }
                }
            }
        }
    }

    // --- Navigation & Shell Actions ---

    fun selectTab(tab: AppTab) = _uiState.update { it.copy(selectedTab = tab) }

    fun setEngineMode(mode: EngineMode) {
        prefs.engineMode = mode
        _uiState.update { it.copy(engineMode = mode) }
        if (mode == EngineMode.SHIZUKU_BT) {
            btShizukuManager.refreshAll()
        }
    }

    fun setSyncMode(mode: SyncMode) {
        prefs.syncMode = mode
        _uiState.update { it.copy(syncMode = mode) }
        showBanner(
            if (mode == SyncMode.AUTO) "Auto Sync active — periodic drift checks enabled"
            else "Manual Sync — adjust per-speaker ms sliders directly"
        )
    }

    fun setMeshRole(role: MeshRole) {
        _uiState.update { it.copy(meshRole = role) }
        if (role == MeshRole.HOST) {
            wifiEngine.stopReceiver()
        } else {
            wifiEngine.stopHostServer()
            wifiEngine.startDiscoveryListener()
        }
    }

    fun setControlMenuVisible(visible: Boolean) =
        _uiState.update { it.copy(showControlMenu = visible) }

    fun setLimitationsSheetVisible(visible: Boolean) =
        _uiState.update { it.copy(showLimitationsSheet = visible) }

    fun setManualJoinDialogVisible(visible: Boolean) =
        _uiState.update { it.copy(showManualJoinDialog = visible) }

    fun dismissBanner() = _uiState.update { it.copy(statusBanner = null) }

    // --- Permissions & External System Links ---

    fun refreshPermissions() {
        val hasNotif = NowPlayingBridge.hasNotificationAccess(appContext)
        val hasMic = driftEngine.hasMicPermission()
        val hasBt = btShizukuManager.hasBluetoothPermission()
        _uiState.update {
            it.copy(
                hasNotificationAccess = hasNotif,
                hasMicPermission = hasMic,
                hasBluetoothPermission = hasBt
            )
        }
        btShizukuManager.refreshAll()
        wifiEngine.refreshLocalIp()
    }

    fun openNotificationAccessSettings() = btShizukuManager.openNotificationListenerSettings()
    fun openBluetoothSettings() = btShizukuManager.openBluetoothSettings()
    fun openSoundSettings() = btShizukuManager.openSoundSettings()
    fun openShizukuApp() = btShizukuManager.openShizukuApp()
    fun requestShizukuPermission() = btShizukuManager.requestShizukuPermission()

    // --- Playback Controls ---

    fun togglePlayPause() {
        val current = _uiState.value.track
        if (current.isExternalSession) {
            NowPlayingBridge.togglePlayPause()
        } else {
            if (audioEngine.isPlaying.value) audioEngine.stop() else audioEngine.start()
        }
    }

    fun skipNext() {
        if (_uiState.value.track.isExternalSession) {
            NowPlayingBridge.skipNext()
        } else {
            showBanner("Local deck playing single track — pick another file or use Spotify")
        }
    }

    fun skipPrevious() {
        if (_uiState.value.track.isExternalSession) {
            NowPlayingBridge.skipPrevious()
        } else if (audioEngine.isPlaying.value) {
            audioEngine.stop()
            audioEngine.start()
        }
    }

    fun loadLocalAudioFile(uri: Uri) {
        val name = audioEngine.resolveDisplayName(uri)
        audioEngine.loadLocalFile(uri)
        _uiState.update {
            it.copy(
                track = NowPlayingTrack(
                    title = name,
                    artist = "Local Audio File",
                    album = "Wi-Fi Host Broadcast",
                    sourceApp = "Local File",
                    isPlaying = true,
                    localUri = uri,
                    isReferenceLoop = false
                )
            )
        }
        audioEngine.start()
        showBanner("Loaded \"$name\" for multi-speaker playback")
    }

    fun activateReferenceLoop() {
        audioEngine.selectReferenceLoop()
        _uiState.update {
            it.copy(
                track = NowPlayingTrack(
                    title = "Aurora Reference Loop",
                    artist = "Built-in PCM Sync Deck",
                    album = "AuraSync Host Audio",
                    sourceApp = "Local Deck",
                    isPlaying = true,
                    isReferenceLoop = true
                )
            )
        }
        audioEngine.start()
        showBanner("Reference Loop active — ready for Wi-Fi sync & drift check")
    }

    // --- Wi-Fi Host / Receiver Controls ---

    fun toggleHostServer() {
        if (wifiEngine.serverRunning.value) {
            wifiEngine.stopHostServer()
            showBanner("Wi-Fi Host stopped")
        } else {
            wifiEngine.startHostServer()
            showBanner("Wi-Fi Host started on ${wifiEngine.localIp.value}:${WifiSyncEngine.TCP_PORT}")
        }
    }

    fun joinHost(ipAddress: String) {
        wifiEngine.connectAsReceiver(ipAddress.trim())
        _uiState.update { it.copy(meshRole = MeshRole.RECEIVER, showManualJoinDialog = false) }
        showBanner("Connecting to Host $ipAddress...")
    }

    fun disconnectReceiver() {
        wifiEngine.stopReceiver()
        showBanner("Disconnected from Host")
    }

    // --- Volume & Latency Mixer Controls ---

    fun setGroupVolume(volume: Int) {
        val clamped = volume.coerceIn(0, 100)
        prefs.groupVolume = clamped
        _uiState.update { it.copy(groupVolume = clamped, groupMuted = if (clamped > 0) false else it.groupMuted) }
        applyLocalSpeakerGain()
        pushAllRemoteVolumes()
    }

    fun toggleGroupMute() {
        val nextMute = !_uiState.value.groupMuted
        _uiState.update { it.copy(groupMuted = nextMute) }
        applyLocalSpeakerGain()
        pushAllRemoteVolumes()
    }

    fun setSpeakerVolume(speakerId: String, volume: Int) {
        val clamped = volume.coerceIn(0, 100)
        prefs.saveSpeakerVolume(speakerId, clamped)
        _uiState.update { state ->
            state.copy(
                wifiSpeakers = state.wifiSpeakers.map { sp ->
                    if (sp.id == speakerId) sp.copy(volume = clamped, preDuckVolume = clamped, isMuted = clamped == 0)
                    else sp
                }
            )
        }
        if (speakerId == localSpeakerId) {
            applyLocalSpeakerGain()
        } else {
            val eff = effectiveVolumePercent(clamped, false)
            wifiEngine.sendVolume(speakerId, eff)
        }
    }

    fun toggleSpeakerMute(speakerId: String) {
        var nextMuted = false
        var spVol = 80
        _uiState.update { state ->
            state.copy(
                wifiSpeakers = state.wifiSpeakers.map { sp ->
                    if (sp.id == speakerId) {
                        nextMuted = !sp.isMuted
                        spVol = sp.volume
                        sp.copy(isMuted = nextMuted)
                    } else sp
                }
            )
        }
        if (speakerId == localSpeakerId) {
            applyLocalSpeakerGain()
        } else {
            wifiEngine.sendMute(speakerId, nextMuted)
            wifiEngine.sendVolume(speakerId, effectiveVolumePercent(spVol, nextMuted))
        }
    }

    fun setSpeakerDelayMs(speakerId: String, offsetMs: Int) {
        val clamped = offsetMs.coerceIn(0, 1500)
        prefs.saveSpeakerOffsetMs(speakerId, clamped)
        _uiState.update { state ->
            state.copy(
                wifiSpeakers = state.wifiSpeakers.map { sp ->
                    if (sp.id == speakerId) {
                        sp.copy(
                            latencyOffsetMs = clamped,
                            lastCheckHealth = CheckHealth.ADJUSTED,
                            lastCheckNote = "Offset set to ${clamped} ms"
                        )
                    } else sp
                }
            )
        }
        if (speakerId == localSpeakerId) {
            audioEngine.setDelayMs(clamped)
        } else {
            wifiEngine.sendDelay(speakerId, clamped)
        }
    }

    // --- Drift Check Config & Execution ---

    fun updateDriftConfig(transform: (DriftCheckConfig) -> DriftCheckConfig) {
        val updated = transform(_uiState.value.driftConfig)
        prefs.driftConfig = updated
        _uiState.update {
            it.copy(
                driftConfig = updated,
                secondsUntilNextCheck = updated.intervalMinutes * 60
            )
        }
    }

    fun pingSingleSpeaker(speakerId: String) {
        val sp = _uiState.value.wifiSpeakers.firstOrNull { it.id == speakerId } ?: return
        if (_uiState.value.isDriftCheckRunning) return
        viewModelScope.launch {
            runCheckForSpeaker(sp)
        }
    }

    fun runDriftCheckCycle() {
        if (_uiState.value.isDriftCheckRunning) return
        val targets = _uiState.value.wifiSpeakers.filter { it.supportsIsolatedPing && it.isConnected }
        if (targets.isEmpty()) {
            showBanner("No controllable speakers ready for acoustic drift check")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isDriftCheckRunning = true) }
            try {
                for (speaker in targets) {
                    runCheckForSpeaker(speaker)
                    delay(280L)
                }
            } finally {
                _uiState.update {
                    it.copy(
                        isDriftCheckRunning = false,
                        activeCheckingSpeakerId = null,
                        secondsUntilNextCheck = it.driftConfig.intervalMinutes * 60
                    )
                }
            }
        }
    }

    private suspend fun runCheckForSpeaker(speaker: SpeakerEndpoint) {
        val cfg = _uiState.value.driftConfig
        val duckVol = cfg.duckVolumePercent.coerceIn(10, 80)

        _uiState.update { state ->
            state.copy(
                activeCheckingSpeakerId = speaker.id,
                wifiSpeakers = state.wifiSpeakers.map { sp ->
                    if (sp.id == speaker.id) {
                        sp.copy(
                            isDucking = cfg.autoDuckEnabled,
                            preDuckVolume = sp.volume,
                            volume = if (cfg.autoDuckEnabled) sp.volume.coerceAtMost(duckVol) else sp.volume,
                            lastCheckHealth = CheckHealth.CHECKING,
                            lastCheckNote = "Sending ${cfg.frequencyMode.label} probe..."
                        )
                    } else sp
                }
            )
        }

        // Duck ONLY this speaker without interrupting music
        if (cfg.autoDuckEnabled) {
            if (speaker.id == localSpeakerId) {
                applyLocalSpeakerGain(overrideVolume = speaker.volume.coerceAtMost(duckVol))
            } else {
                wifiEngine.sendDuck(speaker.id, true, duckVol)
            }
            delay(180L)
        }

        val measurement = driftEngine.measureAcousticDelay(
            mode = cfg.frequencyMode,
            triggerRemotePlayback = if (speaker.id == localSpeakerId) null else {
                { wifiEngine.sendPingTone(speaker.id, cfg.frequencyMode) }
            }
        )

        // Restore exact original volume smoothly
        if (cfg.autoDuckEnabled) {
            if (speaker.id == localSpeakerId) {
                applyLocalSpeakerGain(overrideVolume = speaker.volume)
            } else {
                wifiEngine.sendDuck(speaker.id, false, speaker.volume)
            }
        }

        var appliedDelta = 0
        val newOffset = if (measurement.measuredOffsetMs != null && _uiState.value.syncMode == SyncMode.AUTO) {
            val delta = measurement.measuredOffsetMs - speaker.latencyOffsetMs
            if (abs(delta) >= 6) {
                appliedDelta = delta.coerceIn(-40, 40)
                val target = (speaker.latencyOffsetMs + appliedDelta).coerceIn(0, 1500)
                prefs.saveSpeakerOffsetMs(speaker.id, target)
                if (speaker.id == localSpeakerId) audioEngine.setDelayMs(target)
                else wifiEngine.sendDelay(speaker.id, target)
                target
            } else speaker.latencyOffsetMs
        } else {
            speaker.latencyOffsetMs
        }

        val health = when {
            !measurement.success -> CheckHealth.UNMEASURED
            appliedDelta != 0 -> CheckHealth.ADJUSTED
            else -> CheckHealth.ALIGNED
        }

        val statusSummary = when {
            !measurement.success -> measurement.note
            appliedDelta != 0 -> "Drift corrected (${if (appliedDelta > 0) "+" else ""}${appliedDelta} ms)"
            else -> "Locked in sync (±${measurement.measuredOffsetMs ?: 0} ms)"
        }

        val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val event = DriftCheckEvent(
            id = nextEventId++,
            timestampLabel = timeFmt,
            speakerName = speaker.name,
            toneLabel = cfg.frequencyMode.label,
            measuredOffsetMs = measurement.measuredOffsetMs,
            appliedDeltaMs = appliedDelta,
            correlationPercent = measurement.correlationPercent,
            statusText = statusSummary,
            isSuccess = measurement.success
        )

        _uiState.update { state ->
            state.copy(
                correlationWaveform = measurement.envelopePreview,
                driftHistory = (listOf(event) + state.driftHistory).take(25),
                wifiSpeakers = state.wifiSpeakers.map { sp ->
                    if (sp.id == speaker.id) {
                        sp.copy(
                            isDucking = false,
                            volume = speaker.volume,
                            latencyOffsetMs = newOffset,
                            measuredDriftMs = measurement.measuredOffsetMs ?: sp.measuredDriftMs,
                            lastCheckHealth = health,
                            lastCheckNote = statusSummary
                        )
                    } else sp
                }
            )
        }
        showBanner("${speaker.name}: $statusSummary")
    }

    private fun handleIncomingHostCommand(
        volume: Int?,
        muted: Boolean?,
        delayMs: Int?,
        ducking: Boolean?,
        pingMode: ToneFrequencyMode?
    ) {
        if (volume != null) {
            audioEngine.setVolumeGain(volume / 100f)
        }
        if (muted != null) {
            audioEngine.setVolumeGain(if (muted) 0f else (_uiState.value.groupVolume / 100f))
        }
        if (delayMs != null) {
            audioEngine.setDelayMs(delayMs)
        }
        if (ducking != null) {
            val targetVol = if (ducking) _uiState.value.driftConfig.duckVolumePercent else _uiState.value.groupVolume
            audioEngine.setVolumeGain(targetVol / 100f)
        }
        if (pingMode != null) {
            viewModelScope.launch {
                driftEngine.playProbeBurst(pingMode, gain = 0.7f)
            }
        }
    }

    private fun effectiveVolumePercent(speakerVolume: Int, speakerMuted: Boolean): Int {
        val state = _uiState.value
        if (state.groupMuted || speakerMuted) return 0
        return ((state.groupVolume / 100f) * (speakerVolume / 100f) * 100f).toInt().coerceIn(0, 100)
    }

    private fun applyLocalSpeakerGain(overrideVolume: Int? = null) {
        val local = _uiState.value.wifiSpeakers.firstOrNull { it.id == localSpeakerId }
        val vol = overrideVolume ?: local?.volume ?: 80
        val muted = local?.isMuted ?: false
        val eff = effectiveVolumePercent(vol, muted)
        audioEngine.setVolumeGain(eff / 100f)
    }

    private fun pushAllRemoteVolumes() {
        _uiState.value.wifiSpeakers
            .filter { it.id != localSpeakerId }
            .forEach { sp ->
                wifiEngine.sendVolume(sp.id, effectiveVolumePercent(sp.volume, sp.isMuted))
            }
    }

    fun resetAllProfiles() {
        prefs.resetAllProfiles()
        _uiState.update { state ->
            state.copy(
                groupVolume = 80,
                groupMuted = false,
                syncMode = SyncMode.AUTO,
                driftConfig = DriftCheckConfig(),
                secondsUntilNextCheck = 600,
                wifiSpeakers = state.wifiSpeakers.map {
                    it.copy(volume = 80, isMuted = false, latencyOffsetMs = 0, lastCheckNote = "Reset")
                },
                driftHistory = emptyList()
            )
        }
        audioEngine.setDelayMs(0)
        applyLocalSpeakerGain()
        showBanner("All profiles and delay offsets reset")
    }

    private fun showBanner(message: String) {
        bannerJob?.cancel()
        _uiState.update { it.copy(statusBanner = message) }
        bannerJob = viewModelScope.launch {
            delay(3200L)
            _uiState.update { if (it.statusBanner == message) it.copy(statusBanner = null) else it }
        }
    }

    override fun onCleared() {
        audioEngine.stop()
        wifiEngine.release()
        btShizukuManager.unregister()
        super.onCleared()
    }
}
