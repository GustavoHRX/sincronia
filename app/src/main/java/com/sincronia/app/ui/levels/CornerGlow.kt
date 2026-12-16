package com.sincronia.app.ui.levels

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Sprint 14 (request of 16/12): when the person goes up one level, a gradient comes out of the top-right
 * corner of the screen, grows, pulses once and fades. Pure timing here, so it can be tested; drawing below.
 */
object CornerGlowFrame {
    /** Same length as the level-up card, which closes after 2.6 s. */
    const val DURATION_MS = 2_600

    private const val GROW_END = 0.35f
    private const val FADE_START = 0.65f

    /** Radius of the gradient as a fraction of the screen diagonal: grows fast (ease out) and then breathes once. */
    fun radius(t: Float): Float {
        val p = t.coerceIn(0f, 1f)
        return if (p < GROW_END) {
            val g = p / GROW_END
            MAX_RADIUS * (1f - (1f - g) * (1f - g) * (1f - g))
        } else {
            val g = (p - GROW_END) / (1f - GROW_END)
            MAX_RADIUS * (1f + 0.06f * sin(g * Math.PI.toFloat()))
        }
    }

    /** Opacity: comes in with the growth, stays, and goes out in the last third. */
    fun alpha(t: Float): Float {
        val p = t.coerceIn(0f, 1f)
        return when {
            p < GROW_END -> p / GROW_END
            p < FADE_START -> 1f
            else -> 1f - (p - FADE_START) / (1f - FADE_START)
        }
    }

    /** Part of the screen diagonal the gradient covers at its largest (the light never reaches the far corner). */
    const val MAX_RADIUS = 0.55f
}

/** Draws the gradient from the top-right corner with the colors of the celebration's theme. Does not take touches. */
@Composable
fun CornerGlow(colors: Pair<Color, Color>, key: Any, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(key) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(CornerGlowFrame.DURATION_MS, easing = LinearEasing))
    }
    Canvas(modifier) {
        val t = progress.value
        val alpha = CornerGlowFrame.alpha(t)
        val radius = CornerGlowFrame.radius(t) * hypot(size.width, size.height)
        if (alpha <= 0f || radius <= 1f) return@Canvas
        val corner = Offset(size.width, 0f)
        drawRect(
            Brush.radialGradient(
                0f to colors.first.copy(alpha = 0.85f * alpha),
                0.45f to colors.second.copy(alpha = 0.45f * alpha),
                1f to Color.Transparent,
                center = corner,
                radius = radius,
            ),
        )
    }
}
