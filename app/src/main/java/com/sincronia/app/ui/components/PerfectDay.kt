package com.sincronia.app.ui.components

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sincronia.app.ui.theme.GoldDeep
import com.sincronia.app.ui.theme.GoldLight
import com.sincronia.app.ui.theme.GoldRingEdge
import kotlin.math.abs
import kotlin.math.min

/** One turn of the shine around the ring. Slow on purpose: a grid full of perfect days should not tire. */
private const val SHINE_MS = 2600

/** Light that runs around the ring. */
private val Shine = Color(0xFFFFFBE6)

/**
 * Sprint 7 (request of 12/12): position of the shine on the gold ring of perfect days, from 0 to 1. One
 * animation for the whole screen, not one per day. With "Remover animações" on in Android, it stays still.
 */
@Composable
fun rememberGoldShine(): () -> Float {
    val context = LocalContext.current
    val still = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    if (still) return { 0.12f }
    val transition = rememberInfiniteTransition(label = "goldShine")
    val position = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(SHINE_MS, easing = LinearEasing)), label = "goldShinePosition")
    return { position.value }
}

/**
 * The gold ring of a perfect day (every habit of the day done), drawn just outside the content, so it never
 * covers a selection border inside. [shine] says where the light is; [boost] (0 to 1) makes it brighter for a moment when the day has
 * just been completed. On the light theme a darker amber line keeps it visible on white.
 */
fun Modifier.goldRing(
    shape: Shape,
    width: Dp,
    lightTheme: Boolean,
    shine: () -> Float,
    boost: () -> Float = { 0f },
    colors: Pair<Color, Color> = GoldDeep to GoldLight,
): Modifier =
    drawWithContent {
        drawContent()
        val strokePx = width.toPx()
        val grow = strokePx + density
        val outline = shape.createOutline(androidx.compose.ui.geometry.Size(size.width + grow, size.height + grow), layoutDirection, this)
        val at = shine()
        val extra = boost()
        val stops = (0..24).map { step ->
            val p = step / 24f
            val distance = min(abs(p - at), 1f - abs(p - at))
            val light = ((0.16f - distance) / 0.16f).coerceIn(0f, 1f)
            val base = lerp(colors.first, colors.second, (0.5f + 0.5f * kotlin.math.sin(p * 6.2832f * 2)).coerceIn(0f, 1f) * 0.6f)
            p to lerp(base, Shine, (light + extra * 0.6f).coerceAtMost(1f))
        }
        translate(-grow / 2, -grow / 2) {
            if (lightTheme) drawOutline(outline, GoldRingEdge, style = Stroke(strokePx + 1.5f * density))
            drawOutline(outline, Brush.sweepGradient(*stops.toTypedArray(), center = androidx.compose.ui.geometry.Offset((size.width + grow) / 2, (size.height + grow) / 2)),
                style = Stroke(strokePx * (1f + extra * 0.5f)))
        }
    }

/** True on the light theme, where the ring gets its darker edge. */
@Composable
fun isLightTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() > 0.5f

/**
 * Sprint 8: the gold link of the streak, from the bottom of a day to the top of the next one (the day below
 * it in the grid), drawn in the gap between them.
 */
fun Modifier.streakLink(lightTheme: Boolean, horizontal: Boolean = false): Modifier = if (horizontal) streakLinkSideways(lightTheme) else drawWithContent {
    drawContent()
    val w = 6.dp.toPx()
    val gap = 8.dp.toPx()
    drawRect(
        Brush.verticalGradient(listOf(GoldDeep, GoldLight), startY = size.height - 2.dp.toPx(), endY = size.height + gap),
        topLeft = androidx.compose.ui.geometry.Offset(size.width / 2 - w / 2, size.height - 2.dp.toPx()),
        size = androidx.compose.ui.geometry.Size(w, gap),
        alpha = if (lightTheme) 1f else 0.9f,
    )
}

/** Sprint 10: the same gold link, from the right side of a day to the next one (weeks now run in rows). */
private fun Modifier.streakLinkSideways(lightTheme: Boolean): Modifier = drawWithContent {
    drawContent()
    val h = 6.dp.toPx()
    val gap = 8.dp.toPx()
    drawRect(
        Brush.horizontalGradient(listOf(GoldDeep, GoldLight), startX = size.width - 2.dp.toPx(), endX = size.width + gap),
        topLeft = androidx.compose.ui.geometry.Offset(size.width - 2.dp.toPx(), size.height / 2 - h / 2),
        size = androidx.compose.ui.geometry.Size(gap, h),
        alpha = if (lightTheme) 1f else 0.9f,
    )
}
