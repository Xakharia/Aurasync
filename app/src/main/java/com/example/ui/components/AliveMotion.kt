package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import com.example.ui.theme.AuroraCobalt
import com.example.ui.theme.DriftAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.OrchidViolet
import com.example.ui.theme.SyncEmerald
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Playful randomized reaction styles triggered whenever the user interacts
 * with any button, toggle, switch, nav item, or setting card.
 */
enum class AliveReactionStyle {
    JELLY_BOUNCE,
    WIGGLE_POP,
    HOP_TILT,
    PULSE_RING,
    TWIST_GLEAM,
    FLOAT_SPARK
}

class AliveReactionState(
    private val scope: CoroutineScope
) {
    val scaleX = Animatable(1f)
    val scaleY = Animatable(1f)
    val rotationZ = Animatable(0f)
    val rotationX = Animatable(0f)
    val translationY = Animatable(0f)
    val burstProgress = Animatable(0f)
    val gleamProgress = Animatable(0f)

    var lastBurstColor: Color = ElectricCyan
        private set
    var burstSeed: Int by mutableIntStateOf(0)
        private set

    private val palette = listOf(ElectricCyan, OrchidViolet, SyncEmerald, AuroraCobalt, DriftAmber)

    fun trigger(style: AliveReactionStyle? = null) {
        val chosen = style ?: AliveReactionStyle.entries[Random.nextInt(AliveReactionStyle.entries.size)]
        lastBurstColor = palette[Random.nextInt(palette.size)]
        burstSeed = Random.nextInt(1, 10_000)

        scope.launch {
            burstProgress.snapTo(0.01f)
            burstProgress.animateTo(1f, animationSpec = tween(460))
            burstProgress.snapTo(0f)
        }
        scope.launch {
            gleamProgress.snapTo(0f)
            gleamProgress.animateTo(1f, animationSpec = tween(520))
            gleamProgress.snapTo(0f)
        }

        when (chosen) {
            AliveReactionStyle.JELLY_BOUNCE -> {
                scope.launch {
                    scaleX.snapTo(0.86f)
                    scaleX.animateTo(1f, spring(dampingRatio = 0.34f, stiffness = Spring.StiffnessMedium))
                }
                scope.launch {
                    scaleY.snapTo(1.16f)
                    scaleY.animateTo(1f, spring(dampingRatio = 0.34f, stiffness = Spring.StiffnessMedium))
                }
            }

            AliveReactionStyle.WIGGLE_POP -> {
                val dir = if (Random.nextBoolean()) 1f else -1f
                scope.launch {
                    scaleX.snapTo(1.09f)
                    scaleY.snapTo(1.09f)
                    launch { scaleX.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium)) }
                    launch { scaleY.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium)) }
                }
                scope.launch {
                    rotationZ.animateTo(7.5f * dir, tween(70))
                    rotationZ.animateTo(-6.0f * dir, tween(80))
                    rotationZ.animateTo(3.2f * dir, tween(70))
                    rotationZ.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium))
                }
            }

            AliveReactionStyle.HOP_TILT -> {
                scope.launch {
                    translationY.animateTo(-14f, tween(90))
                    translationY.animateTo(0f, spring(dampingRatio = 0.38f, stiffness = Spring.StiffnessMedium))
                }
                scope.launch {
                    rotationX.animateTo(18f, tween(90))
                    rotationX.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium))
                }
            }

            AliveReactionStyle.PULSE_RING -> {
                scope.launch {
                    scaleX.snapTo(0.92f)
                    scaleY.snapTo(0.92f)
                    launch { scaleX.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessLow)) }
                    launch { scaleY.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessLow)) }
                }
            }

            AliveReactionStyle.TWIST_GLEAM -> {
                val dir = if (Random.nextBoolean()) 1f else -1f
                scope.launch {
                    rotationZ.animateTo(10f * dir, tween(85))
                    rotationZ.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium))
                }
                scope.launch {
                    scaleX.snapTo(1.12f)
                    scaleY.snapTo(0.94f)
                    launch { scaleX.animateTo(1f, spring(dampingRatio = 0.38f, stiffness = Spring.StiffnessMedium)) }
                    launch { scaleY.animateTo(1f, spring(dampingRatio = 0.38f, stiffness = Spring.StiffnessMedium)) }
                }
            }

            AliveReactionStyle.FLOAT_SPARK -> {
                scope.launch {
                    translationY.animateTo(-10f, tween(110))
                    translationY.animateTo(2f, tween(90))
                    translationY.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium))
                }
                scope.launch {
                    scaleX.snapTo(1.07f)
                    scaleY.snapTo(1.07f)
                    launch { scaleX.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium)) }
                    launch { scaleY.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium)) }
                }
            }
        }
    }
}

@Composable
fun rememberAliveReaction(): AliveReactionState {
    val scope = rememberCoroutineScope()
    return remember(scope) { AliveReactionState(scope) }
}

/**
 * Applies springy jelly/wiggle/hop/twist transforms plus a shimmering diagonal
 * light gleam and subtle particle sparkle ring whenever [state.trigger()] fires.
 */
fun Modifier.aliveReaction(state: AliveReactionState): Modifier = this
    .graphicsLayer {
        scaleX = state.scaleX.value
        scaleY = state.scaleY.value
        rotationZ = state.rotationZ.value
        rotationX = state.rotationX.value
        translationY = state.translationY.value
        cameraDistance = 12f * density
    }
    .drawWithContent {
        drawContent()
        val g = state.gleamProgress.value
        if (g in 0.01f..0.99f) {
            val startX = -size.width * 0.4f + size.width * 1.8f * g
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.32f * (1f - g * 0.4f)),
                        state.lastBurstColor.copy(alpha = 0.22f * (1f - g * 0.5f)),
                        Color.Transparent
                    ),
                    start = Offset(startX, 0f),
                    end = Offset(startX + size.width * 0.35f, size.height)
                )
            )
        }
        val b = state.burstProgress.value
        if (b in 0.01f..0.99f) {
            val alpha = (1f - b) * 0.72f
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = (size.maxDimension * 0.58f) * (0.45f + 0.75f * b)
            drawCircle(
                color = state.lastBurstColor.copy(alpha = alpha * 0.45f),
                radius = maxR,
                center = center,
                style = Stroke(width = (3.5f * (1f - b)).coerceAtLeast(0.8f))
            )
            // 6 tiny orbiting spark dots that burst outward
            val rng = Random(state.burstSeed)
            for (i in 0 until 6) {
                val baseAngle = (i * (2.0 * PI / 6.0)) + rng.nextDouble(-0.35, 0.35)
                val dist = (size.minDimension * 0.28f) + (size.maxDimension * 0.42f * b)
                val px = center.x + (cos(baseAngle) * dist).toFloat()
                val py = center.y + (sin(baseAngle) * dist).toFloat()
                drawCircle(
                    color = state.lastBurstColor.copy(alpha = alpha),
                    radius = (4.5f * (1f - b)).coerceAtLeast(1.2f),
                    center = Offset(px, py)
                )
            }
        }
    }
