package com.sincronia.app.ui.goals

import com.sincronia.app.core.database.GoalEntity
import com.sincronia.app.core.database.GoalHabitEntity
import com.sincronia.app.core.database.HabitCheckEntity
import java.time.LocalDate
import java.time.YearMonth

/** Sprint 7: how a goal counts its time. Stored as text in `goals.period`. */
enum class GoalPeriod {
    /** Starts again on day 1; every month has its own result. */
    MONTHLY,

    /** No end date: counts from the creation until every habit reaches its target (or the goal is archived). */
    OPEN;

    companion object {
        fun of(goal: GoalEntity): GoalPeriod = entries.firstOrNull { it.name == goal.period } ?: MONTHLY
    }
}

/**
 * Sprint 7: pure rules of the goals, tested without Android. A goal has habits attached, each with its own
 * target in times; each check of an attached habit on a day of the period counts 1 time for that habit.
 * The goal is met only when **every** habit reaches its target. The percentage is the sum of the times
 * (each habit capped at its own target) over the sum of the targets, rounded down so 100% only shows
 * when the goal is met.
 */
object GoalProgress {
    const val MIN_TARGET = 1
    const val MAX_TARGET = 999
    const val DEFAULT_TARGET = 10

    enum class Status {
        /** Counting: the period is not over and not every habit reached its target. */
        IN_PROGRESS,

        /** Every habit reached its target. */
        MET,

        /** Monthly goal whose month ended below the target. Goals without an end date never miss. */
        MISSED,

        /** Month before the goal existed (or in the future): nothing to show. */
        NOT_STARTED,

        /** Every attached habit was deleted. */
        NO_HABITS,
    }

    data class HabitCount(val habitId: Long, val done: Int, val target: Int) {
        val reached: Boolean get() = done >= target
    }

    data class Progress(
        val habits: List<HabitCount>,
        val status: Status,
        /** Open goals: the first day every habit reached its target; null otherwise. */
        val metOn: LocalDate? = null,
    ) {
        val done: Int get() = habits.sumOf { minOf(it.done, it.target) }
        val target: Int get() = habits.sumOf { it.target }
        val percent: Int get() = if (target == 0) 0 else (done * 100 / target)
    }

    fun clampTarget(value: Int): Int = value.coerceIn(MIN_TARGET, MAX_TARGET)

    /**
     * Days that count for [goal] when [month] is shown, up to [today]: the month (from the creation day in
     * the first month) for monthly goals; from the creation to today for goals without an end date.
     * Null when the month is before the goal or in the future.
     */
    fun range(goal: GoalEntity, month: YearMonth, today: LocalDate): ClosedRange<LocalDate>? = when (GoalPeriod.of(goal)) {
        GoalPeriod.MONTHLY -> {
            val start = maxOf(month.atDay(1), goal.startDate)
            val end = minOf(month.atEndOfMonth(), today)
            if (start.isAfter(end)) null else start..end
        }
        GoalPeriod.OPEN -> if (goal.startDate.isAfter(today)) null else goal.startDate..today
    }

    fun progress(
        goal: GoalEntity,
        links: List<GoalHabitEntity>,
        checks: Collection<HabitCheckEntity>,
        month: YearMonth,
        today: LocalDate,
    ): Progress {
        val own = links.filter { it.goalId == goal.id }
        val range = range(goal, month, today)
        if (own.isEmpty()) return Progress(emptyList(), Status.NO_HABITS)
        if (range == null) return Progress(own.map { HabitCount(it.habitId, 0, it.targetCount) }, Status.NOT_STARTED)
        val counts = own.map { link ->
            HabitCount(link.habitId, checks.count { it.habitId == link.habitId && it.date in range }, link.targetCount)
        }
        val met = counts.all { it.reached }
        return when (GoalPeriod.of(goal)) {
            GoalPeriod.MONTHLY -> {
                val monthOver = month.atEndOfMonth().isBefore(today)
                Progress(counts, if (met) Status.MET else if (monthOver) Status.MISSED else Status.IN_PROGRESS)
            }
            GoalPeriod.OPEN -> Progress(counts, if (met) Status.MET else Status.IN_PROGRESS,
                metOn = if (met) metOn(own, checks, range) else null)
        }
    }

    /** First day, walking from the start of [range], on which every habit had reached its target. */
    private fun metOn(links: List<GoalHabitEntity>, checks: Collection<HabitCheckEntity>, range: ClosedRange<LocalDate>): LocalDate? {
        val ids = links.mapTo(HashSet()) { it.habitId }
        val byDay = checks.filter { it.habitId in ids && it.date in range }.groupBy { it.date }
        val done = HashMap<Long, Int>()
        var day = range.start
        while (!day.isAfter(range.endInclusive)) {
            byDay[day]?.forEach { done[it.habitId] = (done[it.habitId] ?: 0) + 1 }
            if (links.all { (done[it.habitId] ?: 0) >= it.targetCount }) return day
            day = day.plusDays(1)
        }
        return null
    }

    /** Goals that matter in [month]: monthly goals that already existed, and open goals while still counting. */
    fun shownIn(goal: GoalEntity, month: YearMonth, current: YearMonth): Boolean = when (GoalPeriod.of(goal)) {
        GoalPeriod.MONTHLY -> !goal.startDate.isAfter(month.atEndOfMonth())
        GoalPeriod.OPEN -> month == current && !goal.startDate.isAfter(month.atEndOfMonth())
    }
}
