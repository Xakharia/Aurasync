package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.EngineMode
import com.example.model.MainUiState
import com.example.ui.components.GlassBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassPillButton
import com.example.ui.components.GlassSliderRow
import com.example.ui.components.aliveReaction
import com.example.ui.components.rememberAliveReaction
import com.example.ui.theme.AuroraCobalt
import com.example.ui.theme.DriftAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassBorderBright
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OnAccentDark
import com.example.ui.theme.OrchidViolet
import com.example.ui.theme.SyncEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun NowPlayingScreen(
    state: MainUiState,
    onTogglePlayPause: () -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onPickLocalFile: () -> Unit,
    onStartReferenceLoop: () -> Unit,
    onGroupVolumeChange: (Int) -> Unit,
    onToggleGroupMute: () -> Unit,
    onRunCheckNow: () -> Unit,
    onEnableNotificationAccess: () -> Unit,
    onOpenMixer: () -> Unit,
    contentPadding: PaddingValues
) {
    val activeSpeakerCount = if (state.engineMode == EngineMode.WIFI_MESH) {
        state.wifiSpeakers.count { it.isConnected }
    } else {
        state.bluetoothSpeakers.count { it.isConnected }.coerceAtLeast(1)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 18.dp
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // External Now Playing Notification Access nudge (only if not yet granted)
        if (!state.hasNotificationAccess) {
            item {
                val bannerReaction = rememberAliveReaction()
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .aliveReaction(bannerReaction)
                        .clickable {
                            bannerReaction.trigger()
                            onEnableNotificationAccess()
                        }
                        .testTag("notification_access_banner"),
                    shape = RoundedCornerShape(18.dp),
                    accentGlow = true
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Show music from Spotify, YT Music & more",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Tap to allow Notification Access for live track display",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        // Hero Frosted Artwork & Track Card
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                shape = RoundedCornerShape(28.dp),
                elevated = true,
                accentGlow = state.track.isPlaying,
                amberGlow = state.isDriftCheckRunning
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassBadge(
                            text = if (state.track.isExternalSession) state.track.sourceApp.uppercase()
                            else if (state.track.isReferenceLoop) "PCM REF LOOP" else "LOCAL FILE",
                            color = if (state.track.isPlaying) ElectricCyan else TextSecondary
                        )
                        GlassBadge(
                            text = "$activeSpeakerCount ${if (activeSpeakerCount == 1) "OUTPUT" else "OUTPUTS"}",
                            color = SyncEmerald,
                            modifier = Modifier.clickable { onOpenMixer() }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Album Art Frame with luminous rim
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .widthIn(max = 260.dp)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .border(
                                width = 1.5.dp,
                                brush = Brush.linearGradient(
                                    listOf(
                                        GlassBorderBright,
                                        ElectricCyan.copy(alpha = if (state.track.isPlaying) 0.5f else 0.15f),
                                        OrchidViolet.copy(alpha = 0.35f)
                                    )
                                ),
                                shape = RoundedCornerShape(24.dp)
                            )
                    ) {
                        val art = state.track.artwork
                        if (art != null) {
                            Image(
                                bitmap = art.asImageBitmap(),
                                contentDescription = stringResource(R.string.cd_album_art),
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_default_album),
                                contentDescription = stringResource(R.string.cd_album_art),
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = state.track.title,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = state.track.artist,
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Live Audio Waveform Visualizer
                    LiveWaveformBars(
                        levels = state.liveWaveformLevels,
                        isPlaying = state.track.isPlaying,
                        isChecking = state.isDriftCheckRunning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                    )

                    if (state.track.durationMs > 0L || state.track.positionMs > 0L) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatMs(state.track.positionMs),
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                text = if (state.track.durationMs > 0L) formatMs(state.track.durationMs) else "LIVE",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Transport Controls
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        GlassIconButton(
                            icon = Icons.Rounded.SkipPrevious,
                            contentDescription = stringResource(R.string.cd_prev_track),
                            onClick = onSkipPrev,
                            size = 52.dp,
                            modifier = Modifier.testTag("prev_track_button")
                        )
                        val playReaction = rememberAliveReaction()
                        Box(
                            modifier = Modifier
                                .aliveReaction(playReaction)
                                .minimumInteractiveComponentSize()
                                .size(70.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(ElectricCyan, AuroraCobalt, OrchidViolet)
                                    )
                                )
                                .border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                                .clickable {
                                    playReaction.trigger()
                                    onTogglePlayPause()
                                }
                                .testTag("play_pause_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (state.track.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.cd_play_pause),
                                tint = OnAccentDark,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        GlassIconButton(
                            icon = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(R.string.cd_next_track),
                            onClick = onSkipNext,
                            size = 52.dp,
                            modifier = Modifier.testTag("next_track_button")
                        )
                    }
                }
            }
        }

        // Source Deck Quick Actions (Local File Picker / Reference Loop for Wi-Fi Sync)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassPillButton(
                    text = "Pick Audio",
                    icon = Icons.Rounded.FolderOpen,
                    onClick = onPickLocalFile,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_audio_button")
                )
                GlassPillButton(
                    text = "Ref Loop",
                    icon = Icons.Rounded.GraphicEq,
                    selected = !state.track.isExternalSession && state.track.isReferenceLoop && state.track.isPlaying,
                    onClick = onStartReferenceLoop,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("reference_loop_button")
                )
            }
        }

        // Compact Group Volume Glass Card
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                shape = RoundedCornerShape(22.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GlassIconButton(
                        icon = if (state.groupMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = stringResource(R.string.cd_mute_toggle),
                        onClick = onToggleGroupMute,
                        active = state.groupMuted,
                        modifier = Modifier.testTag("home_group_mute_button")
                    )
                    GlassSliderRow(
                        label = "Group Master Volume",
                        valueText = if (state.groupMuted) "MUTED" else "${state.groupVolume}%",
                        value = state.groupVolume.toFloat(),
                        valueRange = 0f..100f,
                        onValueChange = { onGroupVolumeChange(it.toInt()) },
                        accentColor = if (state.groupMuted) DriftAmber else ElectricCyan,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Live 10-Minute Sync Guard Strip
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                shape = RoundedCornerShape(22.dp),
                amberGlow = state.isDriftCheckRunning
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                (if (state.isDriftCheckRunning) DriftAmber else ElectricCyan).copy(alpha = 0.16f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Radar,
                            contentDescription = null,
                            tint = if (state.isDriftCheckRunning) DriftAmber else ElectricCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.isDriftCheckRunning) "Checking speaker sync..."
                            else "${state.driftConfig.intervalMinutes}-Min Sync Guard",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (state.isDriftCheckRunning) "Ducking active speaker softly"
                            else "Next ${state.driftConfig.frequencyMode.label} check in ${formatSeconds(state.secondsUntilNextCheck)}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = if (state.isDriftCheckRunning) DriftAmber else TextSecondary,
                                fontFamily = MonoFontFamily
                            )
                        )
                    }
                    GlassPillButton(
                        text = if (state.isDriftCheckRunning) "Busy" else "Check",
                        onClick = onRunCheckNow,
                        enabled = !state.isDriftCheckRunning,
                        selected = !state.isDriftCheckRunning,
                        modifier = Modifier.testTag("home_check_now_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveWaveformBars(
    levels: List<Float>,
    isPlaying: Boolean,
    isChecking: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val barCount = levels.size.coerceAtLeast(1)
        val gap = 4.dp.toPx()
        val totalGap = gap * (barCount - 1)
        val barWidth = ((size.width - totalGap) / barCount).coerceAtLeast(2f)
        val activeBrush = if (isChecking) {
            Brush.verticalGradient(listOf(DriftAmber, Color(0xFFFF7A3D)))
        } else {
            Brush.verticalGradient(listOf(ElectricCyan, AuroraCobalt, OrchidViolet))
        }

        levels.forEachIndexed { idx, raw ->
            val hRatio = if (isPlaying || isChecking) raw.coerceIn(0.12f, 1f) else 0.14f
            val h = size.height * hRatio
            val x = idx * (barWidth + gap)
            val y = (size.height - h) / 2f
            drawRoundRect(
                brush = activeBrush,
                topLeft = Offset(x, y),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                alpha = if (isPlaying || isChecking) 0.92f else 0.35f
            )
        }
    }
}

fun formatSeconds(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    return "%02d:%02d".format(s / 60, s % 60)
}

private fun formatMs(ms: Long): String {
    val s = (ms / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(s / 60, s % 60)
}
