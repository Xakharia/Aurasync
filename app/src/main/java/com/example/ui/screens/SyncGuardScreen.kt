package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DriftCheckConfig
import com.example.model.DriftCheckEvent
import com.example.model.MainUiState
import com.example.model.ToneFrequencyMode
import com.example.ui.components.GlassBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPillButton
import com.example.ui.components.GlassSegmentedSwitch
import com.example.ui.components.GlassSliderRow
import com.example.ui.components.aliveReaction
import com.example.ui.components.rememberAliveReaction
import com.example.ui.theme.AuroraCobalt
import com.example.ui.theme.DriftAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OrchidViolet
import com.example.ui.theme.SyncEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SyncGuardScreen(
    state: MainUiState,
    onUpdateConfig: ((DriftCheckConfig) -> DriftCheckConfig) -> Unit,
    onRunCheckNow: () -> Unit,
    onRequestMicPermission: () -> Unit,
    contentPadding: PaddingValues
) {
    val cfg = state.driftConfig
    val totalSec = (cfg.intervalMinutes * 60).coerceAtLeast(1)
    val progress = 1f - (state.secondsUntilNextCheck.toFloat() / totalSec.toFloat()).coerceIn(0f, 1f)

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
        // Countdown Ring Hero Card
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                shape = RoundedCornerShape(28.dp),
                elevated = true,
                accentGlow = cfg.enabled && !state.isDriftCheckRunning,
                amberGlow = state.isDriftCheckRunning
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${cfg.intervalMinutes}-Min Sync Guard",
                            style = MaterialTheme.typography.titleLarge
                        )
                        val guardReaction = rememberAliveReaction()
                        Switch(
                            checked = cfg.enabled,
                            onCheckedChange = { enabled ->
                                guardReaction.trigger()
                                onUpdateConfig { it.copy(enabled = enabled) }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = ElectricCyan.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier
                                .aliveReaction(guardReaction)
                                .testTag("drift_guard_switch")
                        )
                    }

                    Box(
                        modifier = Modifier.size(164.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 10.dp.toPx()
                            drawArc(
                                color = Color.White.copy(alpha = 0.12f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                brush = if (state.isDriftCheckRunning) {
                                    Brush.sweepGradient(listOf(DriftAmber, Color(0xFFFF7A3D), DriftAmber))
                                } else {
                                    Brush.sweepGradient(listOf(ElectricCyan, AuroraCobalt, OrchidViolet, ElectricCyan))
                                },
                                startAngle = -90f,
                                sweepAngle = if (state.isDriftCheckRunning) 360f else (progress * 360f).coerceAtLeast(8f),
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (state.isDriftCheckRunning) "PING" else formatSeconds(state.secondsUntilNextCheck),
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = MonoFontFamily,
                                    color = if (state.isDriftCheckRunning) DriftAmber else TextPrimary
                                )
                            )
                            Text(
                                text = if (state.isDriftCheckRunning) "measuring..." else cfg.frequencyMode.label,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    if (state.correlationWaveform.isNotEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Last Echo Correlation Envelope",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                val bars = state.correlationWaveform
                                val gap = 3.dp.toPx()
                                val bw = ((size.width - gap * (bars.size - 1)) / bars.size).coerceAtLeast(2f)
                                bars.forEachIndexed { i, v ->
                                    val h = size.height * v.coerceIn(0.06f, 1f)
                                    drawRoundRect(
                                        color = if (v > 0.72f) SyncEmerald else ElectricCyan.copy(alpha = 0.7f),
                                        topLeft = Offset(i * (bw + gap), size.height - h),
                                        size = Size(bw, h),
                                        cornerRadius = CornerRadius(bw / 2f, bw / 2f)
                                    )
                                }
                            }
                        }
                    }

                    GlassPillButton(
                        text = if (state.isDriftCheckRunning) "Running Drift Check..." else "Run Drift Check Now",
                        icon = Icons.Rounded.Radar,
                        enabled = !state.isDriftCheckRunning,
                        selected = true,
                        onClick = onRunCheckNow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("run_drift_check_button")
                    )
                }
            }
        }

        // Mic permission banner if missing
        if (!state.hasMicPermission) {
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
                        Icon(Icons.Rounded.Mic, contentDescription = null, tint = DriftAmber)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Microphone Loopback", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Allow mic access to detect speaker echo arrival and auto-adjust delay.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        GlassPillButton(
                            text = "Allow",
                            selected = true,
                            onClick = onRequestMicPermission,
                            modifier = Modifier.testTag("allow_mic_button")
                        )
                    }
                }
            }
        }

        // Probe Frequency & Auto-Duck Configuration Card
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
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Calibration Probe", style = MaterialTheme.typography.titleLarge)

                    GlassSegmentedSwitch(
                        options = ToneFrequencyMode.entries.map { it.label },
                        selectedIndex = ToneFrequencyMode.entries.indexOf(cfg.frequencyMode),
                        onSelect = { idx ->
                            onUpdateConfig { it.copy(frequencyMode = ToneFrequencyMode.entries[idx]) }
                        }
                    )
                    Text(
                        text = cfg.frequencyMode.subtitle,
                        style = MaterialTheme.typography.bodySmall
                    )

                    Text("Check Interval", style = MaterialTheme.typography.titleMedium)
                    val intervals = listOf(1, 5, 10, 15)
                    GlassSegmentedSwitch(
                        options = intervals.map { "${it}m" },
                        selectedIndex = intervals.indexOf(cfg.intervalMinutes).coerceAtLeast(2),
                        onSelect = { idx ->
                            onUpdateConfig { it.copy(intervalMinutes = intervals[idx]) }
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Duck Active Speaker", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Lowers only the speaker being checked without pausing music",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        val duckReaction = rememberAliveReaction()
                        Switch(
                            checked = cfg.autoDuckEnabled,
                            onCheckedChange = { v ->
                                duckReaction.trigger()
                                onUpdateConfig { it.copy(autoDuckEnabled = v) }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = DriftAmber.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier.aliveReaction(duckReaction)
                        )
                    }

                    GlassSliderRow(
                        label = "Duck Volume Target",
                        valueText = "${cfg.duckVolumePercent}%",
                        value = cfg.duckVolumePercent.toFloat(),
                        valueRange = 10f..80f,
                        enabled = cfg.autoDuckEnabled,
                        accentColor = DriftAmber,
                        onValueChange = { v -> onUpdateConfig { it.copy(duckVolumePercent = v.toInt()) } }
                    )
                }
            }
        }

        // Drift Check History Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Calibration Log", style = MaterialTheme.typography.titleMedium)
                GlassBadge(text = "${state.driftHistory.size} EVENTS", color = TextSecondary)
            }
        }

        if (state.driftHistory.isEmpty()) {
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = TextMuted)
                        Text(
                            text = "No drift checks run yet. Tap Run Drift Check Now or play audio for 10 minutes.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        } else {
            items(state.driftHistory, key = { it.id }) { event ->
                DriftEventCard(event)
            }
        }
    }
}

@Composable
private fun DriftEventCard(event: DriftCheckEvent) {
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
                imageVector = if (event.isSuccess) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (event.isSuccess) SyncEmerald else DriftAmber,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.speakerName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = event.statusText,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = event.timestampLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily)
                )
                if (event.correlationPercent > 0) {
                    Text(
                        text = "${event.correlationPercent}% SNR",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (event.isSuccess) SyncEmerald else DriftAmber
                        )
                    )
                }
            }
        }
    }
}
