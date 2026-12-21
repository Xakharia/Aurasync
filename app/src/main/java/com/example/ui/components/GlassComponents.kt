package com.example.ui.components

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AuroraCobalt
import com.example.ui.theme.DriftAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassBorderAmber
import com.example.ui.theme.GlassBorderBright
import com.example.ui.theme.GlassBorderCyan
import com.example.ui.theme.GlassBorderSoft
import com.example.ui.theme.GlassElevatedBottom
import com.example.ui.theme.GlassElevatedTop
import com.example.ui.theme.GlassTintBottom
import com.example.ui.theme.GlassTintTop
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OnAccentDark
import com.example.ui.theme.OrchidViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-bleed midnight obsidian background with real ambient aurora photography
 * and animated diffused radial orbs blurred on API 31+ behind sharp glass UI.
 */
@Composable
fun AmbientGlassBackground(
    isPlaying: Boolean,
    isChecking: Boolean,
    content: @Composable BoxScope.() -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "ambient_orbs")
    val driftPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPlaying) 14000 else 24000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_phase"
    )
    val accentColor by animateColorAsState(
        targetValue = if (isChecking) DriftAmber else ElectricCyan,
        animationSpec = tween(600),
        label = "ambient_accent"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidObsidian)
    ) {
        // Blurred ambient layer — NEVER blurs foreground UI controls
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        renderEffect = RenderEffect.createBlurEffect(
                            90f, 90f, Shader.TileMode.CLAMP
                        ).asComposeRenderEffect()
                    }
                    alpha = 0.92f
                }
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_ambient_bg),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = if (isPlaying) 0.34f else 0.22f), Color.Transparent),
                        center = Offset(w * (0.28f + 0.14f * sin(driftPhase)), h * (0.20f + 0.08f * cos(driftPhase))),
                        radius = w * 0.65f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(OrchidViolet.copy(alpha = 0.26f), Color.Transparent),
                        center = Offset(w * (0.78f - 0.12f * cos(driftPhase)), h * (0.48f + 0.10f * sin(driftPhase))),
                        radius = w * 0.62f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(AuroraCobalt.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(w * (0.45f + 0.15f * cos(driftPhase)), h * 0.85f),
                        radius = w * 0.60f
                    )
                )
            }
        }
        // Dark veil for strong legibility behind translucent frosted cards
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0x55060912),
                            Color(0x70060912),
                            Color(0x95060912)
                        )
                    )
                )
        )
        content()
    }
}

/**
 * Primary frosted liquid-glass surface with multi-stop tint, specular rim lighting,
 * and optional glow state for active or ducking cards.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    elevated: Boolean = false,
    accentGlow: Boolean = false,
    amberGlow: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val fillBrush = if (elevated) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.11f),
                Color.White.copy(alpha = 0.06f),
                Color.White.copy(alpha = 0.13f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.16f),
                Color.White.copy(alpha = 0.07f),
                Color.White.copy(alpha = 0.04f),
                Color.White.copy(alpha = 0.09f)
            )
        )
    }

    val borderBrush = when {
        amberGlow -> Brush.linearGradient(
            listOf(GlassBorderAmber, GlassBorderSoft, DriftAmber.copy(alpha = 0.55f))
        )
        accentGlow -> Brush.linearGradient(
            listOf(GlassBorderCyan, GlassBorderSoft, ElectricCyan.copy(alpha = 0.55f))
        )
        else -> Brush.linearGradient(
            listOf(GlassBorderBright, Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.26f))
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                when {
                    amberGlow -> DriftAmber.copy(alpha = 0.10f)
                    accentGlow -> ElectricCyan.copy(alpha = 0.08f)
                    elevated -> Color(0x660B1224)
                    else -> Color(0x4D0B1120)
                },
                shape
            )
            .background(fillBrush, shape)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .drawBehind {
                // Crisp frosted glass specular top highlight
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.42f), Color.Transparent)
                    ),
                    start = Offset(size.width * 0.08f, 1.5f),
                    end = Offset(size.width * 0.92f, 1.5f),
                    strokeWidth = 2f
                )
                // Soft bottom caustic rim
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            (if (amberGlow) DriftAmber else ElectricCyan).copy(alpha = 0.18f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(size.width * 0.18f, size.height - 1.5f),
                    end = Offset(size.width * 0.82f, size.height - 1.5f),
                    strokeWidth = 1.5f
                )
            },
        content = content
    )
}

@Composable
fun GlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    selected: Boolean = false,
    enabled: Boolean = true
) {
    val reaction = rememberAliveReaction()
    val bgBrush = if (selected) {
        Brush.horizontalGradient(listOf(ElectricCyan, AuroraCobalt))
    } else {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.07f)))
    }
    val borderColor = if (selected) Color.White.copy(alpha = 0.56f) else GlassBorderBright.copy(alpha = 0.30f)
    val contentColor = when {
        !enabled -> TextMuted
        selected -> OnAccentDark
        else -> TextPrimary
    }

    Box(
        modifier = modifier
            .aliveReaction(reaction)
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(50))
            .background(bgBrush)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .clickable(enabled = enabled) {
                reaction.trigger()
                onClick()
            }
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = TextPrimary,
    active: Boolean = false,
    size: Dp = 48.dp
) {
    val reaction = rememberAliveReaction()
    val fill = if (active) ElectricCyan.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.12f)
    val border = if (active) GlassBorderCyan else GlassBorderBright.copy(alpha = 0.28f)
    Box(
        modifier = modifier
            .aliveReaction(reaction)
            .minimumInteractiveComponentSize()
            .size(size)
            .clip(CircleShape)
            .background(fill)
            .border(1.dp, border, CircleShape)
            .clickable {
                reaction.trigger()
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) ElectricCyan else tint,
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
fun GlassSegmentedSwitch(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val reaction = rememberAliveReaction()
    BoxWithConstraints(
        modifier = modifier
            .aliveReaction(reaction)
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(50))
            .background(Color(0x5A0A1020))
            .border(1.dp, GlassBorderSoft.copy(alpha = 0.36f), RoundedCornerShape(50))
            .padding(4.dp)
    ) {
        val segWidth = maxWidth / options.size.coerceAtLeast(1)
        val thumbOffset by animateDpAsState(
            targetValue = segWidth * selectedIndex,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.62f),
            label = "seg_thumb"
        )
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .width(segWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.horizontalGradient(
                        listOf(ElectricCyan.copy(alpha = 0.32f), AuroraCobalt.copy(alpha = 0.30f))
                    )
                )
                .border(1.dp, GlassBorderCyan, RoundedCornerShape(50))
        )
        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { idx, label ->
                val isSelected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            reaction.trigger()
                            onSelect(idx)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = if (isSelected) TextPrimary else TextSecondary,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun GlassBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(50),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.42f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                color = color,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.SemiBold
            ),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1
        )
    }
}

@Composable
fun GlassSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    enabled: Boolean = true,
    accentColor: Color = ElectricCyan,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = if (enabled) TextSecondary else TextMuted
                )
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = if (enabled) accentColor else TextMuted,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = if (enabled) Color.White else TextMuted,
                activeTrackColor = accentColor,
                inactiveTrackColor = Color.White.copy(alpha = 0.14f),
                disabledThumbColor = TextMuted.copy(alpha = 0.5f),
                disabledActiveTrackColor = TextMuted.copy(alpha = 0.25f)
            )
        )
    }
}
