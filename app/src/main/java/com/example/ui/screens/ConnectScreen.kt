package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SettingsBluetooth
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.EngineMode
import com.example.model.MainUiState
import com.example.model.MeshRole
import com.example.model.ShizukuStatus
import com.example.network.WifiSyncEngine
import com.example.ui.components.GlassBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassPillButton
import com.example.ui.components.GlassSegmentedSwitch
import com.example.ui.theme.AlertRose
import com.example.ui.theme.DriftAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassBorderSoft
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OrchidViolet
import com.example.ui.theme.SyncEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ConnectScreen(
    state: MainUiState,
    onEngineModeChange: (EngineMode) -> Unit,
    onMeshRoleChange: (MeshRole) -> Unit,
    onToggleHostServer: () -> Unit,
    onOpenManualJoin: () -> Unit,
    onJoinHost: (String) -> Unit,
    onDisconnectReceiver: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onRequestShizukuPermission: () -> Unit,
    onOpenShizukuApp: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onOpenSoundSettings: () -> Unit,
    onRefreshHardware: () -> Unit,
    onShowLimitations: () -> Unit,
    contentPadding: PaddingValues
) {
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
        // Primary Dual-Engine Mode Switch
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                shape = RoundedCornerShape(24.dp),
                elevated = true
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Multi-Speaker Engine",
                        style = MaterialTheme.typography.titleLarge
                    )
                    GlassSegmentedSwitch(
                        options = EngineMode.entries.map { it.label },
                        selectedIndex = EngineMode.entries.indexOf(state.engineMode),
                        onSelect = { onEngineModeChange(EngineMode.entries[it]) },
                        modifier = Modifier.testTag("engine_mode_switch")
                    )
                    Text(
                        text = if (state.engineMode == EngineMode.WIFI_MESH)
                            "Real multi-speaker sync over Wi-Fi with independent delay buffers, volume ducking & isolated acoustic pings."
                        else
                            "Real Shizuku + Bluetooth / LE Audio (Auracast) controller for supported hardware & system audio output routing.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        if (state.engineMode == EngineMode.WIFI_MESH) {
            // Wi-Fi Host / Receiver Card
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(26.dp),
                    accentGlow = state.wifiServerRunning || state.connectedToHost != null
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_speaker_node),
                                contentDescription = "Wireless speaker node",
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, GlassBorderSoft, RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Wi-Fi Sync Mesh",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = state.meshStatusMessage,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }

                        GlassSegmentedSwitch(
                            options = MeshRole.entries.map { it.label },
                            selectedIndex = MeshRole.entries.indexOf(state.meshRole),
                            onSelect = { onMeshRoleChange(MeshRole.entries[it]) },
                            modifier = Modifier.testTag("mesh_role_switch")
                        )

                        if (state.meshRole == MeshRole.HOST) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Host Address", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = "${state.localIpAddress}:${WifiSyncEngine.TCP_PORT}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = ElectricCyan,
                                            fontFamily = MonoFontFamily
                                        )
                                    )
                                }
                                GlassBadge(
                                    text = "${(state.wifiSpeakers.size - 1).coerceAtLeast(0)} JOINED",
                                    color = if (state.wifiServerRunning) SyncEmerald else TextMuted
                                )
                            }
                            GlassPillButton(
                                text = if (state.wifiServerRunning) "Stop Host Broadcast" else "Start Wi-Fi Host",
                                icon = Icons.Rounded.Wifi,
                                selected = !state.wifiServerRunning,
                                onClick = onToggleHostServer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("toggle_host_button")
                            )
                        } else {
                            if (state.connectedToHost != null) {
                                GlassBadge(
                                    text = "CONNECTED TO ${state.connectedToHost.ipAddress}",
                                    color = SyncEmerald
                                )
                                GlassPillButton(
                                    text = "Disconnect Receiver",
                                    onClick = onDisconnectReceiver,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                GlassPillButton(
                                    text = "Enter Host IP Manually",
                                    icon = Icons.Rounded.Lan,
                                    selected = true,
                                    onClick = onOpenManualJoin,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("manual_join_button")
                                )
                            }
                        }
                    }
                }
            }

            // Discovered Hosts (Receiver Mode)
            if (state.meshRole == MeshRole.RECEIVER && state.discoveredHosts.isNotEmpty()) {
                items(state.discoveredHosts, key = { it.ipAddress }) { host ->
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Wifi,
                                contentDescription = null,
                                tint = ElectricCyan
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(host.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${host.ipAddress}:${host.port}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            GlassPillButton(
                                text = "Join",
                                selected = true,
                                onClick = { onJoinHost(host.ipAddress) }
                            )
                        }
                    }
                }
            }
        } else {
            // Shizuku Live Status & Hardware Capability Card
            item {
                val report = state.shizukuReport
                val statusColor = when (report.status) {
                    ShizukuStatus.ACTIVE_SHELL, ShizukuStatus.ACTIVE_ROOT -> SyncEmerald
                    ShizukuStatus.NEEDS_PERMISSION -> DriftAmber
                    ShizukuStatus.STOPPED -> DriftAmber
                    ShizukuStatus.NOT_INSTALLED -> AlertRose
                }
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(26.dp),
                    elevated = true,
                    accentGlow = report.status == ShizukuStatus.ACTIVE_SHELL || report.status == ShizukuStatus.ACTIVE_ROOT
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = null,
                                    tint = statusColor
                                )
                                Column {
                                    Text("Shizuku Bridge", style = MaterialTheme.typography.titleLarge)
                                    Text(report.androidVersionLabel, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            GlassIconButton(
                                icon = Icons.Rounded.Refresh,
                                contentDescription = "Refresh Shizuku and Bluetooth status",
                                onClick = onRefreshHardware
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassBadge(text = report.status.label.uppercase(), color = statusColor)
                            GlassBadge(
                                text = if (report.leAudioBroadcastSupported) "AURACAST HW" else "NO AURACAST TX",
                                color = if (report.leAudioBroadcastSupported) SyncEmerald else OrchidViolet
                            )
                        }

                        Text(
                            text = report.diagnosticSummary,
                            style = MaterialTheme.typography.bodyMedium
                        )

                        if (report.activeAudioOutputs.isNotEmpty()) {
                            Text(
                                text = "Active outputs: ${report.activeAudioOutputs.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            when (report.status) {
                                ShizukuStatus.NEEDS_PERMISSION -> GlassPillButton(
                                    text = "Authorize Shizuku",
                                    selected = true,
                                    onClick = onRequestShizukuPermission,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("authorize_shizuku_button")
                                )
                                ShizukuStatus.STOPPED -> GlassPillButton(
                                    text = "Open Shizuku",
                                    selected = true,
                                    onClick = onOpenShizukuApp,
                                    modifier = Modifier.weight(1f)
                                )
                                else -> GlassPillButton(
                                    text = "Bluetooth Settings",
                                    icon = Icons.Rounded.SettingsBluetooth,
                                    selected = true,
                                    onClick = onOpenBluetoothSettings,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            GlassPillButton(
                                text = "Audio Output",
                                icon = Icons.Rounded.Tune,
                                onClick = onOpenSoundSettings,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Bluetooth Permission Prompt (if missing on API 31+)
            if (!state.hasBluetoothPermission) {
                item {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp),
                        shape = RoundedCornerShape(22.dp),
                        amberGlow = true
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.Bluetooth, contentDescription = null, tint = DriftAmber)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Bluetooth Permission", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Required to list paired speakers and battery levels.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            GlassPillButton(
                                text = "Allow",
                                selected = true,
                                onClick = onRequestBluetoothPermission,
                                modifier = Modifier.testTag("allow_bt_button")
                            )
                        }
                    }
                }
            }

            // Real Bonded Bluetooth Devices
            items(state.bluetoothSpeakers, key = { it.id }) { dev ->
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bluetooth,
                            contentDescription = null,
                            tint = if (dev.isConnected) SyncEmerald else TextSecondary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = dev.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${dev.transport.badge} • ${dev.address}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        GlassBadge(
                            text = if (dev.isConnected) "CONNECTED" else "PAIRED",
                            color = if (dev.isConnected) SyncEmerald else TextMuted
                        )
                    }
                }
            }
        }

        // Honest Hardware Capability Note Trigger
        item {
            GlassPillButton(
                text = "Platform & Shizuku Limits",
                icon = Icons.Rounded.Info,
                onClick = onShowLimitations,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .testTag("show_limits_button")
            )
        }
    }
}
