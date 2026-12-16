package com.sincronia.app.ui.levels

import com.sincronia.app.core.database.GoalEntity
import com.sincronia.app.core.database.GoalHabitEntity
import com.sincronia.app.core.database.HabitCheckEntity
import com.sincronia.app.core.database.HabitEntity
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sprint 8: how XP is earned. */
class XpRulesTest {
    private val start = LocalDate.of(2026, 12, 1)
    private val habits = (1L..3L).map { HabitEntity(it, "h$it", LocalDate.of(2026, 11, 1), it.toInt()) }

    private fun day(d: Int) = LocalDate.of(2026, 12, d)
    private fun checks(d: Int, vararg ids: Long) = ids.map { HabitCheckEntity(it, day(d)) }
    private fun total(entries: List<XpEntry>) = entries.sumOf { it.amount }

    @Test fun `each habit gives 10, a perfect day gives 30 more, and the streak 5 per day`() {
        val all = checks(1, 1, 2, 3)
        val entries = XpRules.dayEntries(day(1), start, habits, all)
        assertEquals(3, entries.count { it.source == XpSource.HABIT })
        assertEquals(30, entries.single { it.source == XpSource.PERFECT_DAY }.amount)
        assertEquals(5, entries.single { it.source == XpSource.STREAK }.amount)
        assertEquals(65, total(entries))
    }

    // Answer of 12/12: one habit is enough for the streak; the perfect day needs all of them.
    @Test fun `one habit keeps the streak but is not a perfect day`() {
        val all = checks(1, 1) + checks(2, 2) + checks(3, 3) + checks(4, 1)
        val entries = XpRules.dayEntries(day(4), start, habits, all)
        assertEquals(4, XpRules.streak(day(4), start, all))
        assertEquals(20, entries.single { it.source == XpSource.STREAK }.amount)
        assertTrue(entries.none { it.source == XpSource.PERFECT_DAY })
    }

    @Test fun `the streak breaks on an empty day and its bonus stops at 50`() {
        val long = (1..12).flatMap { checks(it, 1) }
        assertEquals(50, XpRules.dayEntries(day(12), start, habits, long).single { it.source == XpSource.STREAK }.amount)
        val broken = (1..5).flatMap { checks(it, 1) } + (7..8).flatMap { checks(it, 1) }
        assertEquals(2, XpRules.streak(day(8), start, broken))
    }

    @Test fun `milestones pay once, on the day the streak reaches them`() {
        val week = (1..8).flatMap { checks(it, 1) }
        val on7 = XpRules.dayEntries(day(7), start, habits, week)
        assertEquals(150, on7.single { it.source == XpSource.STREAK_MILESTONE }.amount)
        assertTrue(XpRules.dayEntries(day(8), start, habits, week).none { it.source == XpSource.STREAK_MILESTONE })
    }

    // Answer of 12/12: days before the start are legacy.
    @Test fun `legacy days give no XP and do not count for the streak`() {
        val all = (LocalDate.of(2026, 11, 25)..day(2)).toList().map { HabitCheckEntity(1, it) }
        assertTrue(XpRules.dayEntries(LocalDate.of(2026, 11, 30), start, habits, all).isEmpty())
        assertEquals(2, XpRules.streak(day(2), start, all))
    }

    @Test fun `only 10 habits a day count`() {
        val many = (1L..14L).map { HabitEntity(it, "h$it", LocalDate.of(2026, 11, 1), it.toInt()) }
        val all = many.map { HabitCheckEntity(it.id, day(1)) }
        assertEquals(10, XpRules.dayEntries(day(1), start, many, all).count { it.source == XpSource.HABIT })
    }

    @Test fun `a monthly goal pays 200 on the day it is met, once per month`() {
        val goal = GoalEntity(1, "Treinar", "MONTHLY", start, position = 0)
        val links = listOf(GoalHabitEntity(1, 1, 3))
        val all = checks(1, 1) + checks(2, 1) + checks(3, 1) + checks(4, 1)
        val on3 = XpRules.dayEntries(day(3), start, habits, all, listOf(goal), links)
        assertEquals(200, on3.single { it.source == XpSource.GOAL_MONTHLY }.amount)
        assertTrue(XpRules.dayEntries(day(4), start, habits, all, listOf(goal), links).none { it.source == XpSource.GOAL_MONTHLY })
        val paid = setOf(1L to YearMonth.of(2026, 12))
        assertTrue(XpRules.dayEntries(day(3), start, habits, all, listOf(goal), links, paid).none { it.source == XpSource.GOAL_MONTHLY })
    }

    @Test fun `an open goal pays 300 on the day it is met`() {
        val goal = GoalEntity(2, "Ler", "OPEN", start, position = 0)
        val links = listOf(GoalHabitEntity(2, 2, 2))
        val all = checks(1, 2) + checks(2, 2)
        assertEquals(300, XpRules.dayEntries(day(2), start, habits, all, listOf(goal), links).single { it.source == XpSource.GOAL_OPEN }.amount)
    }

    @Test fun `unmarking takes the XP of the day back`() {
        assertEquals(0, total(XpRules.dayEntries(day(1), start, habits, emptyList())))
    }

    @Test fun `each theme opens at its prestige and a locked theme cannot be chosen`() {
        assertEquals(AppSkin.NATURE, AppSkin.forPrestiges(1))
        assertEquals(30, AppSkin.MILITARY.level)
        assertEquals(40, AppSkin.SPACE.level)
        assertEquals(AppSkin.DEFAULT, AppSkin.chosen("NATURE", prestiges = 0))
        assertEquals(AppSkin.NATURE, AppSkin.chosen("NATURE", prestiges = 1))
        assertEquals(AppSkin.RETRO, AppSkin.chosen("RETRO", prestiges = 5))
        assertEquals(AppSkin.DEFAULT, AppSkin.chosen("RETRO", prestiges = 1))
        assertEquals(11, AppSkin.entries.size)
    }

    private operator fun LocalDate.rangeTo(end: LocalDate): Sequence<LocalDate> =
        generateSequence(this) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }

    // Sprint 8, part 3 (answers of 12/12): tasks pay 5 or 10 when completed, with no daily limit, once each.
    @Test fun `each completed task pays its own value on the day it was done, with no daily limit`() {
        val tasks = (1L..15L).map { TaskDone(it, if (it % 2 == 0L) 10 else 5, day(3)) }
        val entries = XpRules.taskEntries(tasks, start, day(3), day(3))
        assertEquals(15, entries.size)
        assertTrue(entries.all { it.source == XpSource.TASK && it.date == day(3) })
        assertEquals(7 * 10 + 8 * 5, total(entries))
    }

    @Test fun `a task already paid, one done before the start or outside the days asked does not pay`() {
        val tasks = listOf(TaskDone(1, 5, day(2)), TaskDone(2, 10, day(2)), TaskDone(3, 10, LocalDate.of(2026, 11, 30)),
            TaskDone(4, 5, day(5)))
        val entries = XpRules.taskEntries(tasks, start, LocalDate.of(2026, 11, 1), day(4), paid = setOf(1))
        assertEquals(listOf(2L), entries.map { it.refId })
    }

    @Test fun `only 5 and 10 are valid task values`() {
        assertEquals(setOf(5, 10), XpRules.TASK_VALUES)
        assertTrue(XpRules.taskEntries(listOf(TaskDone(1, 7, day(2))), start, start, day(2)).isEmpty())
    }
}
