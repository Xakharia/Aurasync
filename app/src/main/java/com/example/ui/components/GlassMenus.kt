package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppTab
import com.example.model.EngineMode
import com.example.model.MainUiState
import com.example.model.ShizukuStatus
import com.example.ui.theme.AuroraCobalt
import com.example.ui.theme.DriftAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassBorderBright
import com.example.ui.theme.GlassBorderCyan
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OrchidViolet
import com.example.ui.theme.SyncEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun GlassTopHeader(
    state: MainUiState,
    onOpenMenu: () -> Unit,
    onToggleEngineMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val logoReaction = rememberAliveReaction()
    val badgeReaction = rememberAliveReaction()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .aliveReaction(logoReaction)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(ElectricCyan.copy(alpha = 0.30f), OrchidViolet.copy(alpha = 0.30f))
                        )
                    )
                    .border(1.dp, GlassBorderCyan, CircleShape)
                    .clickable { logoReaction.trigger() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = stringResource(R.string.cd_app_logo),
                    tint = ElectricCyan,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(
                    text = "AuraSync",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = state.engineMode.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (state.engineMode == EngineMode.WIFI_MESH) ElectricCyan else OrchidViolet,
                        fontFamily = MonoFontFamily
                    ),
                    modifier = Modifier
                        .aliveReaction(badgeReaction)
                        .clickable {
                            badgeReaction.trigger()
                            onToggleEngineMode()
                        }
                        .testTag("header_engine_badge")
                )
            }
        }

        GlassIconButton(
            icon = Icons.Rounded.Menu,
            contentDescription = stringResource(R.string.cd_open_menu),
            onClick = onOpenMenu,
            modifier = Modifier.testTag("open_menu_button")
        )
    }
}

@Composable
fun GlassBottomNavBar(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(32.dp),
            elevated = true
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppTab.entries.forEach { tab ->
                    val reaction = rememberAliveReaction()
                    val isSelected = tab == selectedTab
                    val icon = when (tab) {
                        AppTab.PLAYING -> Icons.Rounded.MusicNote
                        AppTab.MIXER -> Icons.Rounded.Tune
                        AppTab.CONNECT -> Icons.Rounded.Wifi
                        AppTab.SYNC -> Icons.Rounded.Radar
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aliveReaction(reaction)
                            .minimumInteractiveComponentSize()
                            .height(52.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(
                                if (isSelected) {
                                    Brush.horizontalGradient(
                                        listOf(ElectricCyan.copy(alpha = 0.28f), AuroraCobalt.copy(alpha = 0.26f))
                                    )
                                } else {
                                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                }
                            )
                            .then(
                                if (isSelected) Modifier.border(1.dp, GlassBorderCyan, RoundedCornerShape(26.dp))
                                else Modifier
                            )
                            .clickable {
                                reaction.trigger()
                                onSelectTab(tab)
                            }
                            .testTag("nav_tab_${tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = tab.label,
                                tint = if (isSelected) ElectricCyan else TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (isSelected) TextPrimary else TextSecondary,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * In-tree animated frosted popup overlay — glides in smoothly while the unfocused
 * background behind it blurs smoothly via RenderEffect.
 */
@Composable
fun GlassPopupOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(240)),
        exit = fadeOut(tween(200))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x66040710))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = scaleIn(
                    initialScale = 0.84f,
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow)
                ) + slideInVertically(
                    initialOffsetY = { it / 10 },
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(tween(220)),
                exit = scaleOut(targetScale = 0.90f, animationSpec = tween(170)) +
                    slideOutVertically(targetOffsetY = { it / 12 }, animationSpec = tween(170)) +
                    fadeOut(tween(160))
            ) {
                Box(
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
fun GlassControlMenuContent(
    state: MainUiState,
    onDismiss: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onRequestMic: () -> Unit,
    onRequestBt: () -> Unit,
    onOpenLimits: () -> Unit,
    onResetProfiles: () -> Unit
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp),
        shape = RoundedCornerShape(30.dp),
        elevated = true,
        accentGlow = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Control Menu", style = MaterialTheme.typography.headlineSmall)
                GlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close),
                    onClick = onDismiss
                )
            }

            MenuStatusRow(
                icon = Icons.Rounded.NotificationsActive,
                title = "Now Playing Bridge",
                subtitle = if (state.hasNotificationAccess) "Connected" else "Tap to enable",
                granted = state.hasNotificationAccess,
                onClick = onOpenNotificationAccess
            )
            MenuStatusRow(
                icon = Icons.Rounded.Mic,
                title = "Microphone Echo Sync",
                subtitle = if (state.hasMicPermission) "Granted" else "Tap to allow",
                granted = state.hasMicPermission,
                onClick = onRequestMic
            )
            MenuStatusRow(
                icon = Icons.Rounded.Bluetooth,
                title = "Bluetooth Discovery",
                subtitle = if (state.hasBluetoothPermission) "Granted" else "Tap to allow",
                granted = state.hasBluetoothPermission,
                onClick = onRequestBt
            )
            MenuStatusRow(
                icon = Icons.Rounded.Security,
                title = "Shizuku Status",
                subtitle = state.shizukuReport.status.label,
                granted = state.shizukuReport.status == ShizukuStatus.ACTIVE_SHELL ||
                    state.shizukuReport.status == ShizukuStatus.ACTIVE_ROOT,
                onClick = onDismiss
            )

            Spacer(modifier = Modifier.height(4.dp))
            GlassPillButton(
                text = "Platform & Shizuku Limits",
                icon = Icons.Rounded.Info,
                onClick = {
                    onDismiss()
                    onOpenLimits()
                },
                modifier = Modifier.fillMaxWidth()
            )
            GlassPillButton(
                text = "Reset All Delay & Volume Profiles",
                icon = Icons.Rounded.RestartAlt,
                onClick = {
                    onResetProfiles()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun MenuStatusRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    val reaction = rememberAliveReaction()
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .aliveReaction(reaction)
            .clickable {
                reaction.trigger()
                onClick()
            },
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = if (granted) SyncEmerald else DriftAmber)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
            }
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (granted) SyncEmerald else DriftAmber,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun ManualJoinHostContent(
    onDismiss: () -> Unit,
    onConnect: (String) -> Unit
) {
    var ip by remember { mutableStateOf("") }
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp),
        shape = RoundedCornerShape(28.dp),
        elevated = true,
        accentGlow = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Join Wi-Fi Host", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Enter the Host phone's local IP address shown in Connect → Host.",
                style = MaterialTheme.typography.bodyMedium
            )
            OutlinedTextField(
                value = ip,
                onValueChange = { ip = it },
                label = { Text("Host IPv4 Address") },
                placeholder = { Text("e.g. 192.168.1.42") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("host_ip_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricCyan,
                    unfocusedBorderColor = GlassBorderBright.copy(alpha = 0.35f),
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedLabelColor = ElectricCyan,
                    unfocusedLabelColor = TextSecondary
                )
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassPillButton(
                    text = "Cancel",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                GlassPillButton(
                    text = "Connect",
                    selected = true,
                    enabled = ip.isNotBlank(),
                    onClick = { onConnect(ip) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("confirm_join_host_button")
                )
            }
        }
    }
}

@Composable
fun GlassLimitationsContent(
    onDismiss: () -> Unit
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp),
        shape = RoundedCornerShape(30.dp),
        elevated = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Hardware & OS Truth", style = MaterialTheme.typography.headlineSmall)
                GlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close),
                    onClick = onDismiss
                )
            }
            LimitNote(
                title = "Wi-Fi Mesh (100% Real Multi-Speaker)",
                body = "Connect each Bluetooth speaker to its own Android phone/tablet on the same Wi-Fi. Every feature works natively: synced PCM audio, per-speaker 0–1500 ms delay buffer, independent volume ducking, and isolated 10-minute ping checks.",
                color = SyncEmerald
            )
            LimitNote(
                title = "Shizuku + LE Audio / Auracast",
                body = "Shizuku (UID 2000) unlocks privileged Auracast diagnostics on Android 13+ phones whose Bluetooth chip supports LE Audio Broadcast. It is strictly for sideloaded installs — not permitted on Google Play.",
                color = ElectricCyan
            )
            LimitNote(
                title = "What Even Shizuku Cannot Override",
                body = "Classic Bluetooth A2DP sends one combined stream when radio firmware only allows one active sink. Per-speaker ms delay buffers and isolated single-speaker tones are intentionally marked Locked (A2DP) instead of being faked.",
                color = DriftAmber
            )
            LimitNote(
                title = "DRM Music Streaming",
                body = "Protected apps like Spotify block internal audio capture. AuraSync reads live track info & play/pause controls via Notification Access, while Wi-Fi multi-speaker streaming plays local audio files or the built-in Reference Loop.",
                color = OrchidViolet
            )
            GlassPillButton(
                text = "Got It",
                selected = true,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun LimitNote(title: String, body: String, color: Color) {
    val reaction = rememberAliveReaction()
    GlassCard(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .aliveReaction(reaction)
            .clickable { reaction.trigger() }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(color = color))
            Text(body, style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
        }
    }
}

@Composable
fun GlassStatusBanner(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reaction = rememberAliveReaction()
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(tween(220)) +
            scaleIn(initialScale = 0.88f, animationSpec = spring(dampingRatio = 0.62f)) +
            slideInVertically(initialOffsetY = { -it }),
        exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.9f),
        modifier = modifier
    ) {
        if (message != null) {
            GlassCard(
                modifier = Modifier
                    .aliveReaction(reaction)
                    .padding(horizontal = 20.dp)
                    .widthIn(max = 520.dp)
                    .clickable {
                        reaction.trigger()
                        onDismiss()
                    },
                shape = RoundedCornerShape(50),
                elevated = true,
                accentGlow = true
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelLarge.copy(color = TextPrimary),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }
        }
    }
}
