package com.sincronia.app.ui.levels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CornerGlowFrameTest {
    @Test fun `starts invisible at the corner and ends invisible`() {
        assertEquals(0f, CornerGlowFrame.radius(0f), 1e-4f)
        assertEquals(0f, CornerGlowFrame.alpha(0f), 1e-4f)
        assertEquals(0f, CornerGlowFrame.alpha(1f), 1e-4f)
    }

    @Test fun `grows only during the first part and stays fully lit in the middle`() {
        val steps = (0..35).map { CornerGlowFrame.radius(it / 100f) }
        assertTrue(steps.zipWithNext().all { (a, b) -> b >= a })
        assertEquals(CornerGlowFrame.MAX_RADIUS, CornerGlowFrame.radius(0.35f), 1e-3f)
        assertEquals(1f, CornerGlowFrame.alpha(0.5f), 1e-4f)
    }

    @Test fun `never covers the whole screen and clamps outside the range`() {
        val all = (-10..110).map { CornerGlowFrame.radius(it / 100f) }
        assertTrue(all.all { it in 0f..0.6f })
        assertEquals(CornerGlowFrame.alpha(1f), CornerGlowFrame.alpha(2f), 1e-4f)
    }

    @Test fun `lasts as long as the level-up card`() {
        assertEquals(2_600, CornerGlowFrame.DURATION_MS)
    }
}
