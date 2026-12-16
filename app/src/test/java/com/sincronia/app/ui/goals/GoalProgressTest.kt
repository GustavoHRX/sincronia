package com.sincronia.app.ui.goals

import com.sincronia.app.core.database.GoalEntity
import com.sincronia.app.core.database.GoalHabitEntity
import com.sincronia.app.core.database.HabitCheckEntity
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sprint 7: counting times, a target per habit, monthly and open goals. */
class GoalProgressTest {
    private val december = YearMonth.of(2026, 12)
    private val today = LocalDate.of(2026, 12, 12)
    private val train = 1L
    private val read = 2L

    private fun goal(period: GoalPeriod, start: LocalDate = LocalDate.of(2026, 11, 1), id: Long = 1) =
        GoalEntity(id = id, title = "Saúde", period = period.name, startDate = start, position = 0)

    private fun checks(habit: Long, vararg days: Int, month: YearMonth = december) =
        days.map { HabitCheckEntity(habit, month.atDay(it)) }

    @Test fun `only the attached habits count, each up to its own target`() {
        val g = goal(GoalPeriod.MONTHLY)
        val links = listOf(GoalHabitEntity(1, train, 12))
        val all = checks(train, 1, 2, 3, 4, 5, 6, 7) + checks(read, 1, 2, 3)
        val progress = GoalProgress.progress(g, links, all, december, today)
        assertEquals(7, progress.done)
        assertEquals(12, progress.target)
        // 7/12 = 58.3%, shown as 58%.
        assertEquals(58, progress.percent)
        assertEquals(GoalProgress.Status.IN_PROGRESS, progress.status)
    }

    // Answer 12 and its confirmation: a goal with several habits is met only when all of them reach their target.
    @Test fun `with separate targets the goal is met only when every habit gets there`() {
        val g = goal(GoalPeriod.MONTHLY)
        val links = listOf(GoalHabitEntity(1, train, 3), GoalHabitEntity(1, read, 2))
        // Reading 5 times does not make up for training only twice.
        val partial = GoalProgress.progress(g, links, checks(train, 1, 2) + checks(read, 1, 2, 3, 4, 5), december, today)
        assertEquals(GoalProgress.Status.IN_PROGRESS, partial.status)
        assertEquals(4, partial.done) // 2 of 3 + 2 of 2 (capped)
        assertEquals(80, partial.percent)
        val full = GoalProgress.progress(g, links, checks(train, 1, 2, 3) + checks(read, 1, 2), december, today)
        assertEquals(GoalProgress.Status.MET, full.status)
        assertEquals(100, full.percent)
    }

    @Test fun `100 percent only shows when the goal is met`() {
        val g = goal(GoalPeriod.MONTHLY)
        val links = listOf(GoalHabitEntity(1, train, 200))
        val many = (1..12).map { HabitCheckEntity(train, december.atDay(it)) }
        assertTrue(GoalProgress.progress(g, links, many, december, today).percent < 100)
    }

    @Test fun `monthly goals start again on day 1 and a month that ended below the target is missed`() {
        val g = goal(GoalPeriod.MONTHLY)
        val links = listOf(GoalHabitEntity(1, train, 4))
        val november = YearMonth.of(2026, 11)
        val all = checks(train, 27, 28, 29, month = november) + checks(train, 1)
        val past = GoalProgress.progress(g, links, all, november, today)
        assertEquals(3, past.done)
        assertEquals(GoalProgress.Status.MISSED, past.status)
        // December only counts its own day 1.
        assertEquals(1, GoalProgress.progress(g, links, all, december, today).done)
    }

    @Test fun `in the month it was created, a monthly goal counts from the creation day`() {
        val g = goal(GoalPeriod.MONTHLY, start = LocalDate.of(2026, 12, 5))
        val links = listOf(GoalHabitEntity(1, train, 10))
        assertEquals(2, GoalProgress.progress(g, links, checks(train, 1, 2, 3, 5, 6), december, today).done)
        assertEquals(GoalProgress.Status.NOT_STARTED,
            GoalProgress.progress(g, links, emptyList(), YearMonth.of(2026, 11), today).status)
    }

    @Test fun `open goals count from the creation across months, are met on the right day and never miss`() {
        val g = goal(GoalPeriod.OPEN, start = LocalDate.of(2026, 11, 28))
        val links = listOf(GoalHabitEntity(1, train, 4))
        val all = checks(train, 27, 29, 30, month = YearMonth.of(2026, 11)) + checks(train, 3, 8)
        val progress = GoalProgress.progress(g, links, all, december, today)
        // 27/11 is before the creation; 29/11, 30/11, 3/12 and 8/12 count.
        assertEquals(GoalProgress.Status.MET, progress.status)
        assertEquals(LocalDate.of(2026, 12, 8), progress.metOn)
        val behind = GoalProgress.progress(g, listOf(GoalHabitEntity(1, train, 50)), all, december, today)
        assertEquals(GoalProgress.Status.IN_PROGRESS, behind.status)
        assertNull(behind.metOn)
    }

    // Unmarking today (still open) can take a goal back from met, as expected until the day locks.
    @Test fun `unmarking today can undo a met goal`() {
        val g = goal(GoalPeriod.OPEN, start = LocalDate.of(2026, 12, 1))
        val links = listOf(GoalHabitEntity(1, train, 2))
        assertEquals(GoalProgress.Status.MET, GoalProgress.progress(g, links, checks(train, 11, 12), december, today).status)
        assertEquals(GoalProgress.Status.IN_PROGRESS, GoalProgress.progress(g, links, checks(train, 11), december, today).status)
    }

    @Test fun `a goal whose habits were all deleted says so`() {
        assertEquals(GoalProgress.Status.NO_HABITS,
            GoalProgress.progress(goal(GoalPeriod.MONTHLY), emptyList(), emptyList(), december, today).status)
    }

    @Test fun `checks in the future or outside the period do not count`() {
        val g = goal(GoalPeriod.MONTHLY)
        val links = listOf(GoalHabitEntity(1, train, 10))
        assertEquals(1, GoalProgress.progress(g, links, checks(train, 12, 13, 20), december, today).done)
    }

    @Test fun `open goals only appear in the current month, monthly goals in every month since they exist`() {
        val current = december
        val open = goal(GoalPeriod.OPEN, start = LocalDate.of(2026, 10, 3))
        val monthly = goal(GoalPeriod.MONTHLY, start = LocalDate.of(2026, 11, 20))
        assertTrue(GoalProgress.shownIn(open, december, current))
        assertFalse(GoalProgress.shownIn(open, YearMonth.of(2026, 11), current))
        assertTrue(GoalProgress.shownIn(monthly, YearMonth.of(2026, 11), current))
        assertFalse(GoalProgress.shownIn(monthly, YearMonth.of(2026, 10), current))
    }

    @Test fun `targets stay between 1 and 999`() {
        assertEquals(1, GoalProgress.clampTarget(0))
        assertEquals(999, GoalProgress.clampTarget(5000))
        assertEquals(12, GoalProgress.clampTarget(12))
    }

    @Test fun `unknown period values are read as monthly`() {
        assertEquals(GoalPeriod.MONTHLY, GoalPeriod.of(goal(GoalPeriod.MONTHLY).copy(period = "WEEKLY")))
        assertEquals(GoalPeriod.OPEN, GoalPeriod.of(goal(GoalPeriod.OPEN)))
    }
}
