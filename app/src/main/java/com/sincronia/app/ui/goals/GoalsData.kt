package com.sincronia.app.ui.goals

import com.sincronia.app.core.database.GoalDao
import com.sincronia.app.core.database.GoalEntity
import com.sincronia.app.core.database.GoalHabitEntity
import com.sincronia.app.core.database.HabitCheckEntity
import com.sincronia.app.core.database.HabitDao
import com.sincronia.app.core.database.HabitEntity
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/** Sprint 7: everything a goal needs to show its progress, read together. */
data class GoalsSnapshot(
    val goals: List<GoalEntity> = emptyList(),
    val links: List<GoalHabitEntity> = emptyList(),
    val habits: List<HabitEntity> = emptyList(),
    val checks: List<HabitCheckEntity> = emptyList(),
) {
    fun linksOf(goal: GoalEntity): List<GoalHabitEntity> = links.filter { it.goalId == goal.id }
    fun habitName(id: Long): String = habits.firstOrNull { it.id == id }?.name.orEmpty()
    fun goalsOf(habitId: Long): List<GoalEntity> = goals.filter { goal -> links.any { it.goalId == goal.id && it.habitId == habitId } }
    fun progress(goal: GoalEntity, month: YearMonth, today: LocalDate): GoalProgress.Progress =
        GoalProgress.progress(goal, links, checks, month, today)
}

/** Reads the goals, their habits and the checks since the oldest goal began (progress is never stored). */
@OptIn(ExperimentalCoroutinesApi::class)
class GoalsData @Inject constructor(private val goals: GoalDao, private val habits: HabitDao) {
    fun snapshot(today: LocalDate): Flow<GoalsSnapshot> {
        val goalList = goals.observeGoals()
        val since = goalList.map { list -> list.minOfOrNull { it.startDate } ?: today }.distinctUntilChanged()
        val checks = since.flatMapLatest { habits.observeChecks(minOf(it, today), today) }
        return combine(goalList, goals.observeLinks(), habits.observeHabits(), checks) { g, l, h, c -> GoalsSnapshot(g, l, h, c) }
    }
}
