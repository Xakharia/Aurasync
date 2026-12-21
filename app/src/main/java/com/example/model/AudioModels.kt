package com.example.model

import android.graphics.Bitmap
import android.net.Uri

enum class AppTab(val label: String) {
    PLAYING("Playing"),
    MIXER("Mixer"),
    CONNECT("Connect"),
    SYNC("Sync")
}

enum class EngineMode(val label: String) {
    WIFI_MESH("Wi-Fi Mesh"),
    SHIZUKU_BT("Shizuku + BT")
}

enum class SyncMode(val label: String) {
    AUTO("Auto"),
    MANUAL("Manual")
}

enum class MeshRole(val label: String) {
    HOST("Host"),
    RECEIVER("Receiver")
}

enum class SpeakerTransport(val badge: String) {
    LOCAL_HOST("This Device"),
    WIFI_RECEIVER("Wi-Fi Node"),
    BT_LE_AURACAST("LE Auracast"),
    BT_CLASSIC_A2DP("Classic A2DP")
}

enum class ToneFrequencyMode(
    val label: String,
    val subtitle: String,
    val startHz: Double,
    val endHz: Double
) {
    NEAR_ULTRASONIC(
        label = "18.5 kHz",
        subtitle = "Subtle near-ultrasonic burst",
        startHz = 18500.0,
        endHz = 18500.0
    ),
    AUDIBLE_SOFT(
        label = "2.4 kHz",
        subtitle = "Soft audible sine ping",
        startHz = 2400.0,
        endHz = 2400.0
    ),
    CHIRP_SWEEP(
        label = "1.8–4.2 kHz",
        subtitle = "Matched chirp sweep (noisy rooms)",
        startHz = 1800.0,
        endHz = 4200.0
    )
}

enum class CheckHealth {
    ALIGNED,
    ADJUSTED,
    CHECKING,
    UNMEASURED,
    LOCKED_A2DP
}

data class SpeakerEndpoint(
    val id: String,
    val name: String,
    val address: String,
    val transport: SpeakerTransport,
    val isConnected: Boolean = true,
    val volume: Int = 80,
    val isMuted: Boolean = false,
    val isDucking: Boolean = false,
    val preDuckVolume: Int = 80,
    val latencyOffsetMs: Int = 0,
    val measuredDriftMs: Int = 0,
    val networkRttMs: Int = 0,
    val batteryLevel: Int? = null,
    val lastCheckHealth: CheckHealth = CheckHealth.UNMEASURED,
    val lastCheckNote: String = "Awaiting check",
    val supportsIndependentDelay: Boolean = true,
    val supportsIndependentVolume: Boolean = true,
    val supportsIsolatedPing: Boolean = true
)

data class DiscoveredHost(
    val name: String,
    val ipAddress: String,
    val port: Int,
    val lastSeenMs: Long
)

data class NowPlayingTrack(
    val title: String = "Ready to Sync",
    val artist: String = "Select local audio or connect a music app",
    val album: String = "AuraSync Studio",
    val sourceApp: String = "Local Deck",
    val isPlaying: Boolean = false,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val artwork: Bitmap? = null,
    val isExternalSession: Boolean = false,
    val localUri: Uri? = null,
    val isReferenceLoop: Boolean = false
)

data class DriftCheckConfig(
    val enabled: Boolean = true,
    val intervalMinutes: Int = 10,
    val frequencyMode: ToneFrequencyMode = ToneFrequencyMode.NEAR_ULTRASONIC,
    val autoDuckEnabled: Boolean = true,
    val duckVolumePercent: Int = 35
)

data class DriftCheckEvent(
    val id: Long,
    val timestampLabel: String,
    val speakerName: String,
    val toneLabel: String,
    val measuredOffsetMs: Int?,
    val appliedDeltaMs: Int,
    val correlationPercent: Int,
    val statusText: String,
    val isSuccess: Boolean
)

enum class ShizukuStatus(val label: String) {
    NOT_INSTALLED("Not Installed"),
    STOPPED("Service Stopped"),
    NEEDS_PERMISSION("Permission Required"),
    ACTIVE_SHELL("Active (Shell UID 2000)"),
    ACTIVE_ROOT("Active (Root UID 0)")
}

data class ShizukuHardwareReport(
    val status: ShizukuStatus = ShizukuStatus.NOT_INSTALLED,
    val androidVersionLabel: String = "",
    val leAudioSupported: Boolean = false,
    val leAudioBroadcastSupported: Boolean = false,
    val auracastBroadcastActive: Boolean = false,
    val activeAudioOutputs: List<String> = emptyList(),
    val diagnosticSummary: String = "Checking Shizuku & Bluetooth hardware...",
    val shizukuApiVersion: String = "13.1.5"
)

data class MainUiState(
    val selectedTab: AppTab = AppTab.PLAYING,
    val engineMode: EngineMode = EngineMode.WIFI_MESH,
    val syncMode: SyncMode = SyncMode.AUTO,
    val meshRole: MeshRole = MeshRole.HOST,
    val groupVolume: Int = 80,
    val groupMuted: Boolean = false,
    val track: NowPlayingTrack = NowPlayingTrack(),
    val wifiSpeakers: List<SpeakerEndpoint> = emptyList(),
    val bluetoothSpeakers: List<SpeakerEndpoint> = emptyList(),
    val discoveredHosts: List<DiscoveredHost> = emptyList(),
    val localIpAddress: String = "Unavailable",
    val wifiServerRunning: Boolean = false,
    val connectedToHost: DiscoveredHost? = null,
    val meshStatusMessage: String = "Idle — start Host or join a Host",
    val driftConfig: DriftCheckConfig = DriftCheckConfig(),
    val secondsUntilNextCheck: Int = 600,
    val isDriftCheckRunning: Boolean = false,
    val activeCheckingSpeakerId: String? = null,
    val driftHistory: List<DriftCheckEvent> = emptyList(),
    val correlationWaveform: List<Float> = emptyList(),
    val liveWaveformLevels: List<Float> = List(28) { 0.14f },
    val shizukuReport: ShizukuHardwareReport = ShizukuHardwareReport(),
    val hasNotificationAccess: Boolean = false,
    val hasMicPermission: Boolean = false,
    val hasBluetoothPermission: Boolean = false,
    val showControlMenu: Boolean = false,
    val showLimitationsSheet: Boolean = false,
    val showManualJoinDialog: Boolean = false,
    val statusBanner: String? = null
)
