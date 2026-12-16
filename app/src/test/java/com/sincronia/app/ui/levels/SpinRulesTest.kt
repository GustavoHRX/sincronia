package com.sincronia.app.ui.levels

import java.time.LocalDate
import java.time.LocalTime
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpinRulesTest {
    private val dec15 = LocalDate.of(2026, 12, 15)
    private fun spin(day: LocalDate, prize: SpinPrize) = DaySpin(day, SpinChoice.SPIN, prize)
    private fun decline(day: LocalDate) = DaySpin(day, SpinChoice.DECLINE, null)

    @Test fun `each decline adds a hundredth and each spin takes one`() {
        val days = listOf(decline(dec15.minusDays(3)), decline(dec15.minusDays(2)), decline(dec15.minusDays(1)), spin(dec15, SpinPrize.NORMAL))
        assertEquals(3, SpinRules.semesterBonus(dec15.minusDays(1), days))
        assertEquals(2, SpinRules.semesterBonus(dec15, days))
    }

    @Test fun `the semester bonus never goes below zero`() {
        val days = listOf(spin(dec15.minusDays(2), SpinPrize.DOUBLE), spin(dec15.minusDays(1), SpinPrize.DOUBLE), decline(dec15))
        assertEquals(0, SpinRules.semesterBonus(dec15.minusDays(1), days))
        // The floor holds at every step: two spins at 0 do not leave a debt for the next decline.
        assertEquals(1, SpinRules.semesterBonus(dec15, days))
    }

    @Test fun `the bonus restarts in January and in July`() {
        val days = listOf(decline(LocalDate.of(2026, 12, 30)), decline(LocalDate.of(2026, 12, 31)), decline(LocalDate.of(2027, 1, 1)))
        assertEquals(2, SpinRules.semesterBonus(LocalDate.of(2026, 12, 31), days))
        assertEquals(1, SpinRules.semesterBonus(LocalDate.of(2027, 1, 1), days))
        assertEquals(LocalDate.of(2026, 7, 1), SpinRules.semesterStart(LocalDate.of(2026, 7, 1)))
        assertEquals(LocalDate.of(2026, 1, 1), SpinRules.semesterStart(LocalDate.of(2026, 6, 30)))
    }

    @Test fun `the preview shows the bonus now and after each choice`() {
        val days = listOf(decline(dec15.minusDays(2)), decline(dec15.minusDays(1)))
        assertEquals(SpinPreview(2, 1, 3), SpinRules.preview(dec15, days))
        assertEquals(SpinPreview(0, 0, 1), SpinRules.preview(dec15, emptyList()))
        // On 1 January the bonus of December does not count any more.
        assertEquals(SpinPreview(0, 0, 1), SpinRules.preview(LocalDate.of(2027, 1, 1), listOf(decline(LocalDate.of(2026, 12, 31)))))
    }

    @Test fun `the multiplier is the prize plus the semester bonus`() {
        val days = listOf(decline(dec15.minusDays(3)), decline(dec15.minusDays(2)), decline(dec15.minusDays(1)), spin(dec15, SpinPrize.DOUBLE))
        assertEquals(202, SpinRules.multiplier(dec15, days))
        assertEquals(103, SpinRules.multiplier(dec15.minusDays(1), days))
        // A day without a choice (the app was not opened) is 1x plus the bonus.
        assertEquals(100, SpinRules.multiplier(dec15.minusDays(10), days))
    }

    @Test fun `negative prizes only shrink what the day earns`() {
        assertEquals(100, SpinRules.bonusXp(100, 200))
        assertEquals(-25, SpinRules.bonusXp(100, 75))
        assertEquals(-50, SpinRules.bonusXp(100, 50))
        assertEquals(0, SpinRules.bonusXp(0, 50))
        assertEquals(0, SpinRules.bonusXp(80, 100))
        assertEquals(1, SpinRules.bonusXp(45, 103))
        assertEquals(2, SpinRules.bonusXp(50, 103))
    }

    @Test fun `the roulette asks once a day from 00h01`() {
        assertFalse(SpinRules.shouldAsk(dec15, LocalTime.of(0, 0, 30), emptyList()))
        assertTrue(SpinRules.shouldAsk(dec15, LocalTime.of(0, 1), emptyList()))
        assertFalse(SpinRules.shouldAsk(dec15, LocalTime.NOON, listOf(decline(dec15))))
        assertTrue(SpinRules.shouldAsk(dec15, LocalTime.NOON, listOf(decline(dec15.minusDays(1)))))
    }

    @Test fun `the five prizes come out with the same chance`() {
        val random = Random(42)
        val counts = (1..50_000).map { SpinRules.draw(random) }.groupingBy { it }.eachCount()
        assertEquals(SpinPrize.entries.toSet(), counts.keys)
        counts.values.forEach { assertTrue("$it", it in 9_500..10_500) }
    }

    @Test fun `labels are in Brazilian Portuguese`() {
        assertEquals("1,25x", SpinRules.label(SpinPrize.PLUS_QUARTER))
        assertEquals("−0,50x", SpinRules.label(SpinPrize.MINUS_HALF))
        assertEquals("+0,03x", SpinRules.bonusLabel(3))
        assertEquals("2,03x", SpinRules.multiplierLabel(203))
        assertEquals("1,5x", SpinRules.multiplierLabel(150))
        assertEquals("1x", SpinRules.multiplierLabel(100))
    }

    @Test
    fun labelsUseTheDecimalSeparatorOfTheLanguage() {
        assertEquals("1.25x", SpinRules.label(SpinPrize.PLUS_QUARTER, '.'))
        assertEquals("+0.03x", SpinRules.bonusLabel(3, '.'))
        assertEquals("2.03x", SpinRules.multiplierLabel(203, '.'))
        assertEquals("1.5x", SpinRules.multiplierLabel(150, '.'))
    }
}
