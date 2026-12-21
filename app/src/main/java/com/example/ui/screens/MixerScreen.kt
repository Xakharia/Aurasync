package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CheckHealth
import com.example.model.EngineMode
import com.example.model.MainUiState
import com.example.model.SpeakerEndpoint
import com.example.model.SpeakerTransport
import com.example.model.SyncMode
import com.example.ui.components.GlassBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassPillButton
import com.example.ui.components.GlassSegmentedSwitch
import com.example.ui.components.GlassSliderRow
import com.example.ui.theme.DriftAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OrchidViolet
import com.example.ui.theme.SyncEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MixerScreen(
    state: MainUiState,
    onSyncModeChange: (SyncMode) -> Unit,
    onGroupVolumeChange: (Int) -> Unit,
    onToggleGroupMute: () -> Unit,
    onSpeakerVolumeChange: (String, Int) -> Unit,
    onSpeakerMuteToggle: (String) -> Unit,
    onSpeakerDelayChange: (String, Int) -> Unit,
    onPingSpeaker: (String) -> Unit,
    onOpenConnect: () -> Unit,
    contentPadding: PaddingValues
) {
    val activeList = if (state.engineMode == EngineMode.WIFI_MESH) {
        state.wifiSpeakers
    } else {
        state.bluetoothSpeakers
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
        // Master Group Volume & Sync Mode Card
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                shape = RoundedCornerShape(26.dp),
                elevated = true,
                accentGlow = true
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SpeakerGroup,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Master Mixer",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        GlassBadge(
                            text = state.engineMode.label.uppercase(),
                            color = if (state.engineMode == EngineMode.WIFI_MESH) ElectricCyan else OrchidViolet
                        )
                    }

                    GlassSegmentedSwitch(
                        options = SyncMode.entries.map { "${it.label} Sync" },
                        selectedIndex = SyncMode.entries.indexOf(state.syncMode),
                        onSelect = { onSyncModeChange(SyncMode.entries[it]) },
                        modifier = Modifier.testTag("sync_mode_switch")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GlassIconButton(
                            icon = if (state.groupMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = stringResource(R.string.cd_mute_toggle),
                            onClick = onToggleGroupMute,
                            active = state.groupMuted,
                            modifier = Modifier.testTag("group_mute_button")
                        )
                        GlassSliderRow(
                            label = "Group Volume (${activeList.size} ${if (activeList.size == 1) "speaker" else "speakers"})",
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
        }

        if (activeList.isEmpty()) {
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bluetooth,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (state.engineMode == EngineMode.SHIZUKU_BT)
                                "No paired Bluetooth speakers found"
                            else "No Wi-Fi speaker nodes connected",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (state.engineMode == EngineMode.SHIZUKU_BT)
                                "Grant Bluetooth permission or pair a speaker in Connect tab."
                            else "Start Host mode or join another phone on the same Wi-Fi.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        GlassPillButton(
                            text = "Open Connect",
                            onClick = onOpenConnect,
                            selected = true,
                            modifier = Modifier.testTag("mixer_open_connect_button")
                        )
                    }
                }
            }
        } else {
            items(activeList, key = { it.id }) { speaker ->
                SpeakerMixerCard(
                    speaker = speaker,
                    isChecking = state.activeCheckingSpeakerId == speaker.id,
                    onVolumeChange = { onSpeakerVolumeChange(speaker.id, it) },
                    onMuteToggle = { onSpeakerMuteToggle(speaker.id) },
                    onDelayChange = { onSpeakerDelayChange(speaker.id, it) },
                    onPing = { onPingSpeaker(speaker.id) }
                )
            }
        }
    }
}

@Composable
private fun SpeakerMixerCard(
    speaker: SpeakerEndpoint,
    isChecking: Boolean,
    onVolumeChange: (Int) -> Unit,
    onMuteToggle: () -> Unit,
    onDelayChange: (Int) -> Unit,
    onPing: () -> Unit
) {
    val badgeColor = when {
        speaker.isDucking || isChecking -> DriftAmber
        speaker.lastCheckHealth == CheckHealth.ALIGNED -> SyncEmerald
        speaker.lastCheckHealth == CheckHealth.LOCKED_A2DP -> OrchidViolet
        speaker.transport == SpeakerTransport.WIFI_RECEIVER -> ElectricCyan
        else -> TextSecondary
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .testTag("speaker_card_${speaker.id}"),
        shape = RoundedCornerShape(24.dp),
        amberGlow = speaker.isDucking || isChecking,
        accentGlow = speaker.transport == SpeakerTransport.WIFI_RECEIVER && !isChecking
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = when (speaker.transport) {
                        SpeakerTransport.WIFI_RECEIVER -> Icons.Rounded.Wifi
                        SpeakerTransport.LOCAL_HOST -> Icons.Rounded.Speaker
                        else -> Icons.Rounded.Bluetooth
                    },
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = speaker.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(speaker.transport.badge)
                            if (speaker.networkRttMs > 0) append(" • ${speaker.networkRttMs}ms RTT")
                            if (speaker.batteryLevel != null && speaker.batteryLevel in 0..100) {
                                append(" • ${speaker.batteryLevel}%")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                GlassBadge(
                    text = when {
                        speaker.isDucking || isChecking -> "DUCKING"
                        speaker.lastCheckHealth == CheckHealth.LOCKED_A2DP -> "A2DP"
                        speaker.isConnected -> "LIVE"
                        else -> "PAIRED"
                    },
                    color = badgeColor
                )
            }

            // Per-speaker Volume Control
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassIconButton(
                    icon = if (speaker.isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    contentDescription = stringResource(R.string.cd_mute_toggle),
                    onClick = onMuteToggle,
                    active = speaker.isMuted,
                    modifier = Modifier.testTag("speaker_mute_${speaker.id}")
                )
                GlassSliderRow(
                    label = if (speaker.supportsIndependentVolume) "Speaker Volume" else "Shared System Volume",
                    valueText = if (speaker.isMuted) "MUTED" else "${speaker.volume}%",
                    value = speaker.volume.toFloat(),
                    valueRange = 0f..100f,
                    enabled = speaker.supportsIndependentVolume,
                    onValueChange = { onVolumeChange(it.toInt()) },
                    accentColor = if (speaker.isDucking) DriftAmber else ElectricCyan,
                    modifier = Modifier.weight(1f)
                )
            }

            // Per-speaker Delay Compensation Control (honestly locked on Classic A2DP)
            if (speaker.supportsIndependentDelay) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlassSliderRow(
                        label = "Latency Offset (Delay Compensation)",
                        valueText = "${speaker.latencyOffsetMs} ms",
                        value = speaker.latencyOffsetMs.toFloat(),
                        valueRange = 0f..1500f,
                        onValueChange = { onDelayChange(it.toInt()) },
                        accentColor = SyncEmerald
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassIconButton(
                                icon = Icons.Rounded.Remove,
                                contentDescription = "Decrease delay by 1 ms",
                                onClick = { onDelayChange(speaker.latencyOffsetMs - 1) }
                            )
                            GlassIconButton(
                                icon = Icons.Rounded.Add,
                                contentDescription = "Increase delay by 1 ms",
                                onClick = { onDelayChange(speaker.latencyOffsetMs + 1) }
                            )
                        }
                        GlassPillButton(
                            text = if (isChecking) "Pinging" else "Ping",
                            icon = Icons.Rounded.Radar,
                            enabled = !isChecking,
                            onClick = onPing,
                            modifier = Modifier.testTag("speaker_ping_${speaker.id}")
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = OrchidViolet,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Per-speaker ms delay & isolated ping are locked on Classic A2DP. Switch to Wi-Fi Mesh for independent control.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (speaker.lastCheckNote.isNotBlank()) {
                Text(
                    text = speaker.lastCheckNote,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        color = if (isChecking) DriftAmber else TextMuted
                    )
                )
            }
        }
    }
}
