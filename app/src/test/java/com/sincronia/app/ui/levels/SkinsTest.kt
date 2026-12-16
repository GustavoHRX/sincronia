package com.sincronia.app.ui.levels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sprint 8 (part 2): the 10 prestige themes, each with its own look, celebration and sound. */
class SkinsTest {
    private val prestigeThemes = AppSkin.entries.filter { it != AppSkin.DEFAULT }

    @Test fun `the ten themes open at levels 10, 20 up to 100, in the order of the plan`() {
        assertEquals((1..10).map { it * 10 }, prestigeThemes.map { it.level })
        assertEquals(
            listOf("NATURE", "RETRO", "MILITARY", "SPACE", "OCEAN", "MEDIEVAL", "CYBERPUNK", "ZEN", "STEAMPUNK", "LEGEND"),
            prestigeThemes.map { it.name },
        )
        assertTrue(AppSkin.entries.all { it.available })
    }

    @Test fun `every theme has its own celebration and its own sound`() {
        assertEquals(AppSkin.entries.size, AppSkin.entries.map { it.style.celebration }.toSet().size)
        assertEquals(AppSkin.entries.size, AppSkin.entries.map { it.style.sound }.toSet().size)
    }

    @Test fun `every prestige theme changes the character of Hábitos`() {
        val default = AppSkin.DEFAULT.style.habitsIcon
        assertTrue(prestigeThemes.all { it.style.habitsIcon != default })
    }

    @Test fun `themes unlock one per prestige`() {
        assertEquals(listOf(AppSkin.DEFAULT, AppSkin.NATURE, AppSkin.RETRO), AppSkin.entries.filter { it.isUnlocked(2) })
        assertEquals(AppSkin.entries, AppSkin.entries.filter { it.isUnlocked(10) })
    }
}
