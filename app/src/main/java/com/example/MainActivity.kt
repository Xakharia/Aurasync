package com.example

import android.Manifest
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppTab
import com.example.model.EngineMode
import com.example.ui.components.AmbientGlassBackground
import com.example.ui.components.GlassBottomNavBar
import com.example.ui.components.GlassControlMenuContent
import com.example.ui.components.GlassLimitationsContent
import com.example.ui.components.GlassPopupOverlay
import com.example.ui.components.GlassStatusBanner
import com.example.ui.components.GlassTopHeader
import com.example.ui.components.ManualJoinHostContent
import com.example.ui.screens.ConnectScreen
import com.example.ui.screens.MixerScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.SyncGuardScreen
import com.example.ui.theme.AuraSyncTheme
import com.example.viewmodel.AuraSyncViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: AuraSyncViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AuraSyncTheme {
                AuraSyncApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun AuraSyncApp(viewModel: AuraSyncViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Refresh permissions & Shizuku/Bluetooth status when returning from System Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val anyPopupOpen = state.showControlMenu || state.showManualJoinDialog || state.showLimitationsSheet

    // Back press closes active popup first, then returns to Now Playing
    BackHandler(enabled = anyPopupOpen) {
        viewModel.setControlMenuVisible(false)
        viewModel.setManualJoinDialogVisible(false)
        viewModel.setLimitationsSheetVisible(false)
    }
    BackHandler(enabled = !anyPopupOpen && state.selectedTab != AppTab.PLAYING) {
        viewModel.selectTab(AppTab.PLAYING)
    }

    // Smooth unfocused blur + subtle zoom-out when any menu or popup is open
    val blurRadiusPx by animateFloatAsState(
        targetValue = if (anyPopupOpen) 34f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "unfocused_blur"
    )
    val contentScale by animateFloatAsState(
        targetValue = if (anyPopupOpen) 0.962f else 1f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
        label = "unfocused_scale"
    )

    // Zero-permission system document picker for local audio files
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.loadLocalAudioFile(uri)
        }
    }

    // Runtime microphone permission for real acoustic echo calibration
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshPermissions() }

    // Runtime Bluetooth permissions on Android 12+
    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { viewModel.refreshPermissions() }

    val requestBluetooth: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            btPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN
                )
            )
        } else {
            viewModel.refreshPermissions()
        }
    }

    AmbientGlassBackground(
        isPlaying = state.track.isPlaying,
        isChecking = state.isDriftCheckRunning
    ) {
        // Underlying app layer smoothly blurs & recedes when any menu/popup takes focus
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = contentScale
                    scaleY = contentScale
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurRadiusPx > 0.5f) {
                        renderEffect = RenderEffect.createBlurEffect(
                            blurRadiusPx,
                            blurRadiusPx,
                            Shader.TileMode.CLAMP
                        ).asComposeRenderEffect()
                    }
                }
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                topBar = {
                    GlassTopHeader(
                        state = state,
                        onOpenMenu = { viewModel.setControlMenuVisible(true) },
                        onToggleEngineMode = {
                            val next = if (state.engineMode == EngineMode.WIFI_MESH) {
                                EngineMode.SHIZUKU_BT
                            } else {
                                EngineMode.WIFI_MESH
                            }
                            viewModel.setEngineMode(next)
                        }
                    )
                },
                bottomBar = {
                    GlassBottomNavBar(
                        selectedTab = state.selectedTab,
                        onSelectTab = viewModel::selectTab
                    )
                }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = state.selectedTab,
                        transitionSpec = {
                            (fadeIn(tween(260)) +
                                slideInVertically(
                                    initialOffsetY = { it / 18 },
                                    animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
                                ) +
                                scaleIn(initialScale = 0.965f, animationSpec = tween(260))) togetherWith
                                (fadeOut(tween(180)) +
                                    slideOutVertically(targetOffsetY = { -it / 24 }, animationSpec = tween(180)) +
                                    scaleOut(targetScale = 0.975f, animationSpec = tween(180)))
                        },
                        label = "tab_animated_content"
                    ) { tab ->
                        val padded = PaddingValues(
                            top = innerPadding.calculateTopPadding(),
                            bottom = innerPadding.calculateBottomPadding()
                        )
                        when (tab) {
                            AppTab.PLAYING -> NowPlayingScreen(
                                state = state,
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onSkipPrev = viewModel::skipPrevious,
                                onSkipNext = viewModel::skipNext,
                                onPickLocalFile = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                                onStartReferenceLoop = viewModel::activateReferenceLoop,
                                onGroupVolumeChange = viewModel::setGroupVolume,
                                onToggleGroupMute = viewModel::toggleGroupMute,
                                onRunCheckNow = viewModel::runDriftCheckCycle,
                                onEnableNotificationAccess = viewModel::openNotificationAccessSettings,
                                onOpenMixer = { viewModel.selectTab(AppTab.MIXER) },
                                contentPadding = padded
                            )

                            AppTab.MIXER -> MixerScreen(
                                state = state,
                                onSyncModeChange = viewModel::setSyncMode,
                                onGroupVolumeChange = viewModel::setGroupVolume,
                                onToggleGroupMute = viewModel::toggleGroupMute,
                                onSpeakerVolumeChange = viewModel::setSpeakerVolume,
                                onSpeakerMuteToggle = viewModel::toggleSpeakerMute,
                                onSpeakerDelayChange = viewModel::setSpeakerDelayMs,
                                onPingSpeaker = viewModel::pingSingleSpeaker,
                                onOpenConnect = { viewModel.selectTab(AppTab.CONNECT) },
                                contentPadding = padded
                            )

                            AppTab.CONNECT -> ConnectScreen(
                                state = state,
                                onEngineModeChange = viewModel::setEngineMode,
                                onMeshRoleChange = viewModel::setMeshRole,
                                onToggleHostServer = viewModel::toggleHostServer,
                                onOpenManualJoin = { viewModel.setManualJoinDialogVisible(true) },
                                onJoinHost = viewModel::joinHost,
                                onDisconnectReceiver = viewModel::disconnectReceiver,
                                onRequestBluetoothPermission = requestBluetooth,
                                onRequestShizukuPermission = viewModel::requestShizukuPermission,
                                onOpenShizukuApp = viewModel::openShizukuApp,
                                onOpenBluetoothSettings = viewModel::openBluetoothSettings,
                                onOpenSoundSettings = viewModel::openSoundSettings,
                                onRefreshHardware = viewModel::refreshPermissions,
                                onShowLimitations = { viewModel.setLimitationsSheetVisible(true) },
                                contentPadding = padded
                            )

                            AppTab.SYNC -> SyncGuardScreen(
                                state = state,
                                onUpdateConfig = viewModel::updateDriftConfig,
                                onRunCheckNow = viewModel::runDriftCheckCycle,
                                onRequestMicPermission = {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                contentPadding = padded
                            )
                        }
                    }

                    // Floating Frosted Status Toast Banner
                    GlassStatusBanner(
                        message = state.statusBanner,
                        onDismiss = viewModel::dismissBanner,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = innerPadding.calculateTopPadding() + 6.dp)
                    )
                }
            }
        }

        // Smooth Spring-Animated Glass Popups over Blurred Background
        GlassPopupOverlay(
            visible = state.showControlMenu,
            onDismiss = { viewModel.setControlMenuVisible(false) }
        ) {
            GlassControlMenuContent(
                state = state,
                onDismiss = { viewModel.setControlMenuVisible(false) },
                onOpenNotificationAccess = viewModel::openNotificationAccessSettings,
                onRequestMic = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                onRequestBt = requestBluetooth,
                onOpenLimits = { viewModel.setLimitationsSheetVisible(true) },
                onResetProfiles = viewModel::resetAllProfiles
            )
        }

        GlassPopupOverlay(
            visible = state.showManualJoinDialog,
            onDismiss = { viewModel.setManualJoinDialogVisible(false) }
        ) {
            ManualJoinHostContent(
                onDismiss = { viewModel.setManualJoinDialogVisible(false) },
                onConnect = viewModel::joinHost
            )
        }

        GlassPopupOverlay(
            visible = state.showLimitationsSheet,
            onDismiss = { viewModel.setLimitationsSheetVisible(false) }
        ) {
            GlassLimitationsContent(
                onDismiss = { viewModel.setLimitationsSheetVisible(false) }
            )
        }
    }
}
