package com.sincronia.app.ui.habits

import com.sincronia.app.core.database.HabitCheckEntity
import com.sincronia.app.core.database.HabitEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/** Sprint 4: pure rules of the habit grid, tested without Android. */
object HabitProgress {
    /** Habits that count on [day]: the ones created on that day or before. */
    fun activeOn(day: LocalDate, habits: List<HabitEntity>): List<HabitEntity> = habits.filter { !it.createdOn.isAfter(day) }

    /**
     * Part of the day's square that is green, from 0 to 1: each habit that counts on the day is an equal
     * share (1 habit = whole square, 2 = halves, 3 = thirds...). Null when no habit counts on the day.
     */
    fun fraction(day: LocalDate, habits: List<HabitEntity>, checks: Collection<HabitCheckEntity>): Float? {
        val active = activeOn(day, habits)
        if (active.isEmpty()) return null
        val ids = active.mapTo(HashSet()) { it.id }
        val done = checks.count { it.date == day && it.habitId in ids }
        return done.toFloat() / active.size
    }

    /** Sprint 11: how many shades the habit calendar has, from gray (none done) to the darkest green (all done). */
    const val LEVELS = 5

    /**
     * Sprint 11 (option A of 14/12, GitHub style): shade of the day's square, from 0 to [LEVELS] - 1.
     * 0 = no habit done (or none counts), the last level = every habit done, and the middle ones split the rest
     * (with 4 habits: 1, 2, 3 and 4 done are levels 1 to 4; with 3: levels 1, 2 and 4).
     */
    fun level(fraction: Float?): Int = when {
        fraction == null || fraction <= 0f -> 0
        fraction >= 1f -> LEVELS - 1
        else -> kotlin.math.ceil(fraction * (LEVELS - 2)).toInt().coerceIn(1, LEVELS - 2)
    }

    /**
     * Average of the days of [month] up to [today] that have habits, from 0 to 1; null when none.
     * Future days do not count, so the month is not "behind" before it happens.
     */
    fun monthAverage(month: YearMonth, today: LocalDate, habits: List<HabitEntity>, checks: Collection<HabitCheckEntity>): Float? {
        val last = minOf(month.atEndOfMonth(), today)
        if (last.isBefore(month.atDay(1))) return null
        val values = generateSequence(month.atDay(1)) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }
            .mapNotNull { fraction(it, habits, checks) }.toList()
        return if (values.isEmpty()) null else values.average().toFloat()
    }

    /**
     * Grid of the month as on GitHub: one column per week, rows from Sunday (top) to Saturday (bottom).
     * Cells outside the month are null.
     */
    fun monthColumns(month: YearMonth): List<List<LocalDate?>> {
        val first = month.atDay(1)
        val start = first.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
        val columns = mutableListOf<List<LocalDate?>>()
        var weekStart = start
        while (!weekStart.isAfter(month.atEndOfMonth())) {
            columns += (0L until 7L).map { offset ->
                weekStart.plusDays(offset).takeIf { YearMonth.from(it) == month }
            }
            weekStart = weekStart.plusWeeks(1)
        }
        return columns
    }

    /** Sprint 10: perfect days of [month] up to [today] (every habit of the day done), for the summary card. */
    fun perfectDays(month: YearMonth, today: LocalDate, habits: List<HabitEntity>, checks: Collection<HabitCheckEntity>): Int {
        val last = minOf(month.atEndOfMonth(), today)
        if (last.isBefore(month.atDay(1))) return 0
        return generateSequence(month.atDay(1)) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }
            .count { fraction(it, habits, checks) == 1f }
    }
}
