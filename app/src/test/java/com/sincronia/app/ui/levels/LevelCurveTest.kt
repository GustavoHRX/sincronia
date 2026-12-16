package com.sincronia.app.ui.levels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sprint 8: the faster curve of 12/12 and the prestige every 10 levels. */
class LevelCurveTest {
    @Test fun `each level costs 30 plus 3 times its number, 18150 XP to 100`() {
        assertEquals(33, LevelCurve.cost(1))
        assertEquals(60, LevelCurve.cost(10))
        assertEquals(330, LevelCurve.cost(100))
        assertEquals(465, LevelCurve.totalFor(10))
        assertEquals(18_150, LevelCurve.totalFor(100))
    }

    @Test fun `the level comes from the XP`() {
        assertEquals(0, LevelCurve.levelFor(0))
        assertEquals(0, LevelCurve.levelFor(32))
        assertEquals(1, LevelCurve.levelFor(33))
        assertEquals(10, LevelCurve.levelFor(465))
        assertEquals(100, LevelCurve.levelFor(1_000_000))
    }

    @Test fun `the level stops at 10 until the prestige, and the XP beyond it is kept`() {
        val waiting = LevelCurve.status(xp = 900, prestiges = 0)
        assertEquals(10, waiting.level)
        assertTrue(waiting.canPrestige)
        assertEquals(1f, waiting.fraction)
        // After the prestige the same XP counts at once: 900 XP is past level 10 (465) and 11 (528).
        val after = LevelCurve.status(xp = 900, prestiges = 1)
        assertTrue(after.level > 10)
        assertFalse(after.canPrestige)
        assertEquals(900 - LevelCurve.totalFor(after.level), after.intoLevel)
    }

    @Test fun `the tenth prestige happens at 100 and then the level stays at the top`() {
        val at100 = LevelCurve.status(LevelCurve.totalFor(100), prestiges = 9)
        assertEquals(100, at100.level)
        assertTrue(at100.canPrestige)
        val legend = LevelCurve.status(LevelCurve.totalFor(100) + 5_000, prestiges = 10)
        assertEquals(100, legend.level)
        assertFalse(legend.canPrestige)
        assertTrue(legend.atMax)
    }

    @Test fun `under the cap there is no prestige and the bar shows the way to the next level`() {
        val s = LevelCurve.status(xp = 100, prestiges = 0)
        assertEquals(2, s.level) // 33 + 36 = 69 ≤ 100 < 69 + 39
        assertFalse(s.canPrestige)
        assertEquals(31, s.intoLevel)
        assertEquals(39, s.levelCost)
    }
}
