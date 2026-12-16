package com.sincronia.app.ui.levels

import androidx.compose.foundation.shape.GenericShape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Sprint 8 (part 2): the day shapes of the themes that are not rounded rectangles. */
object SkinShapes {
    /** Cyberpunk: a flat-topped hexagon. */
    val Hexagon = GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        moveTo(w * 0.25f, 0f); lineTo(w * 0.75f, 0f); lineTo(w, h / 2); lineTo(w * 0.75f, h); lineTo(w * 0.25f, h); lineTo(0f, h / 2); close()
    }

    /** Medieval: a shield, flat on top and pointed at the bottom. */
    val Shield = GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, h * 0.55f)
        quadraticTo(w, h * 0.85f, w / 2, h); quadraticTo(0f, h * 0.85f, 0f, h * 0.55f); close()
    }

    /** Steampunk: a gear with 10 teeth. */
    val Gear = GenericShape { size, _ ->
        val cx = size.width / 2
        val cy = size.height / 2
        val outer = min(cx, cy)
        val inner = outer * 0.8f
        val teeth = 10
        for (k in 0 until teeth * 4) {
            val a = (k / (teeth * 4f)) * 2 * PI - PI / 2
            val r = if ((k / 2) % 2 == 0) outer else inner
            val x = cx + (cos(a) * r).toFloat()
            val y = cy + (sin(a) * r).toFloat()
            if (k == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    /** Legend: a five-pointed star. */
    val Star = GenericShape { size, _ ->
        val cx = size.width / 2
        val cy = size.height / 2 + size.height * 0.04f
        val outer = min(cx, cy) * 1.05f
        for (k in 0 until 10) {
            val r = if (k % 2 == 0) outer else outer * 0.5f
            val a = -PI / 2 + k * PI / 5
            val x = cx + (cos(a) * r).toFloat()
            val y = cy + (sin(a) * r).toFloat()
            if (k == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    /** Ocean: a drop (round at the bottom, pointed at the top). */
    val Drop = GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        moveTo(w / 2, 0f)
        cubicTo(w * 0.95f, h * 0.35f, w, h * 0.6f, w, h * 0.68f)
        cubicTo(w, h * 0.9f, w * 0.75f, h, w / 2, h)
        cubicTo(w * 0.25f, h, 0f, h * 0.9f, 0f, h * 0.68f)
        cubicTo(0f, h * 0.6f, w * 0.05f, h * 0.35f, w / 2, 0f)
        close()
    }
}
