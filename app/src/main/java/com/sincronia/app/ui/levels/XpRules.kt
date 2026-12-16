package com.sincronia.app.ui.levels

import com.sincronia.app.core.database.GoalEntity
import com.sincronia.app.core.database.GoalHabitEntity
import com.sincronia.app.core.database.HabitCheckEntity
import com.sincronia.app.core.database.HabitEntity
import com.sincronia.app.ui.goals.GoalPeriod
import com.sincronia.app.ui.goals.GoalProgress
import com.sincronia.app.ui.habits.HabitProgress
import java.time.LocalDate
import java.time.YearMonth

/** Sprint 8: where a piece of XP came from. Stored as text in `xp_ledger.source`. */
enum class XpSource {
    HABIT, PERFECT_DAY, STREAK, STREAK_MILESTONE, GOAL_MONTHLY, GOAL_OPEN, TASK,
    /** Sprint 12: what the daily roulette and the semester bonus added to (or took from) the day's XP. */
    ROULETTE,
}

/** Sprint 8 (part 3): a task done on [completedOn], worth [value] (5 or 10); [refId] is its `task_xp` id. */
data class TaskDone(val refId: Long, val value: Int, val completedOn: LocalDate)

/** One piece of XP of a day; [refId] is the habit, the goal or the milestone (days) when there is one. */
data class XpEntry(val date: LocalDate, val source: XpSource, val refId: Long, val amount: Int)

/**
 * Sprint 8: how XP is earned (plan, answer 1 kept as proposed). Pure, tested without Android.
 * - 10 per habit done, counting up to 10 habits a day;
 * - +30 for a perfect day (every habit of the day, the gold ring);
 * - streak: days in a row with **at least one** habit done (answer 9); +5 per day of streak, up to +50;
 *   milestones at 7, 14, 30, 60, 100 and 365 days, once per streak;
 * - +200 when a monthly goal is met (once per goal and month), +300 when a goal without end date is met.
 * Days before [start] are legacy (answer 10): they give no XP and do not count for the streak.
 */
object XpRules {
    const val PER_HABIT = 10
    const val MAX_HABITS_A_DAY = 10
    const val PERFECT_DAY = 30
    const val STREAK_PER_DAY = 5
    const val STREAK_MAX_A_DAY = 50
    const val GOAL_MONTHLY = 200
    const val GOAL_OPEN = 300
    val MILESTONES = linkedMapOf(7 to 150, 14 to 300, 30 to 750, 60 to 1_500, 100 to 2_500, 365 to 10_000)
    /** Sprint 8 (part 3): what a task can be worth, drawn when it is first seen (in SQL, `TASK_XP_TRIGGER`). */
    val TASK_VALUES = setOf(5, 10)

    /**
     * Sprint 8 (part 3, answers of 12/12): a task gives its XP only when completed (answer 1), on the day it
     * was completed, with no daily limit (answer 3). Each task pays once ever ([paid] holds the ones already in
     * `xp_ledger`), so undoing and redoing it after the day locked does not pay again. Tasks completed before
     * [start] are legacy. Only days in [from]..[to] are read.
     */
    fun taskEntries(tasks: List<TaskDone>, start: LocalDate, from: LocalDate, to: LocalDate, paid: Set<Long> = emptySet()): List<XpEntry> =
        tasks.asSequence()
            .filter { it.refId !in paid && it.value in TASK_VALUES }
            .filter { !it.completedOn.isBefore(maxOf(start, from)) && !it.completedOn.isAfter(to) }
            .distinctBy { it.refId }
            .sortedWith(compareBy({ it.completedOn }, { it.refId }))
            .map { XpEntry(it.completedOn, XpSource.TASK, it.refId, it.value) }
            .toList()

    /** Days in a row, ending on [day], with at least one habit done, counted from [start]. */
    fun streak(day: LocalDate, start: LocalDate, checks: Collection<HabitCheckEntity>): Int {
        val days = checks.mapTo(HashSet()) { it.date }
        var length = 0
        var d = day
        while (!d.isBefore(start) && d in days) {
            length++
            d = d.minusDays(1)
        }
        return length
    }

    /**
     * XP earned on [day]. [awardedMonthly] lists the monthly goals (id, month) already paid, so a goal that
     * is met, loses it (higher target) and is met again in the same month pays once.
     */
    fun dayEntries(
        day: LocalDate,
        start: LocalDate,
        habits: List<HabitEntity>,
        checks: Collection<HabitCheckEntity>,
        goals: List<GoalEntity> = emptyList(),
        links: List<GoalHabitEntity> = emptyList(),
        awardedMonthly: Set<Pair<Long, YearMonth>> = emptySet(),
    ): List<XpEntry> {
        if (day.isBefore(start)) return emptyList()
        val out = mutableListOf<XpEntry>()
        val ofDay = checks.filter { it.date == day }
        val active = HabitProgress.activeOn(day, habits)
        val order = habits.withIndex().associate { it.value.id to it.index }
        ofDay.filter { check -> active.any { it.id == check.habitId } }
            .sortedBy { order[it.habitId] ?: Int.MAX_VALUE }
            .take(MAX_HABITS_A_DAY)
            .forEach { out += XpEntry(day, XpSource.HABIT, it.habitId, PER_HABIT) }
        if (HabitProgress.fraction(day, habits, checks) == 1f) out += XpEntry(day, XpSource.PERFECT_DAY, 0, PERFECT_DAY)
        val streak = streak(day, start, checks)
        if (streak > 0) {
            out += XpEntry(day, XpSource.STREAK, 0, minOf(STREAK_PER_DAY * streak, STREAK_MAX_A_DAY))
            MILESTONES[streak]?.let { out += XpEntry(day, XpSource.STREAK_MILESTONE, streak.toLong(), it) }
        }
        goals.forEach { goal ->
            val month = YearMonth.from(day)
            val own = links.filter { it.goalId == goal.id }
            if (own.isEmpty()) return@forEach
            val metToday = GoalProgress.progress(goal, links, checks, month, day).status == GoalProgress.Status.MET
            val metYesterday = day.minusDays(1).let { y ->
                if (GoalPeriod.of(goal) == GoalPeriod.MONTHLY && YearMonth.from(y) != month) false
                else GoalProgress.progress(goal, links, checks, YearMonth.from(y), y).status == GoalProgress.Status.MET
            }
            if (!metToday || metYesterday) return@forEach
            when (GoalPeriod.of(goal)) {
                GoalPeriod.MONTHLY -> if ((goal.id to month) !in awardedMonthly) out += XpEntry(day, XpSource.GOAL_MONTHLY, goal.id, GOAL_MONTHLY)
                GoalPeriod.OPEN -> out += XpEntry(day, XpSource.GOAL_OPEN, goal.id, GOAL_OPEN)
            }
        }
        return out
    }
}
