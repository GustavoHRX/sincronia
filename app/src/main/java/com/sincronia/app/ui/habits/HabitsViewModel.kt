package com.sincronia.app.ui.habits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sincronia.app.core.database.GoalDao
import com.sincronia.app.core.database.GoalEntity
import com.sincronia.app.core.database.GoalHabitEntity
import com.sincronia.app.core.database.HabitCheckEntity
import com.sincronia.app.core.database.HabitDao
import com.sincronia.app.core.database.HabitEntity
import com.sincronia.app.ui.goals.GoalProgress
import com.sincronia.app.ui.goals.GoalsData
import com.sincronia.app.ui.goals.GoalsSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HabitsUiState(
    val today: LocalDate = LocalDate.now(),
    val month: YearMonth = YearMonth.from(today),
    val selected: LocalDate = today,
    val habits: List<HabitEntity> = emptyList(),
    val checks: List<HabitCheckEntity> = emptyList(),
    /** Sprint 7: the goals, for "Metas deste mês" and the attach menu. */
    val goals: GoalsSnapshot = GoalsSnapshot(),
    val loaded: Boolean = false,
    /** Sprint 8: start of the XP; days before it are legacy and do not count for the streak. */
    val xpStart: LocalDate? = null,
) {
    /** Sprint 8: days of the current streak (at least one habit a day), alive while today or yesterday counts. */
    val streakDays: Set<LocalDate>
        get() {
            val start = xpStart ?: return emptySet()
            val end = if (checks.any { it.date == today }) today else today.minusDays(1)
            val length = com.sincronia.app.ui.levels.XpRules.streak(end, start, checks)
            return (0 until length).mapTo(HashSet()) { end.minusDays(it.toLong()) }
        }
    val streak: Int get() = streakDays.size

    val canGoForward: Boolean get() = month < YearMonth.from(today)

    /** Habits shown under the grid: the ones that count on the selected day. */
    val habitsOfSelectedDay: List<HabitEntity> get() = HabitProgress.activeOn(selected, habits)

    /** Sprint 7: only today and yesterday can be marked; older days are locked. */
    val canEditSelected: Boolean get() = HabitLock.canEdit(selected, today)

    /** Sprint 7: goals shown in "Metas deste mês", with their progress in the month shown. */
    val monthGoals: List<Pair<GoalEntity, GoalProgress.Progress>>
        get() = goals.goals.filter { !it.archived && GoalProgress.shownIn(it, month, YearMonth.from(today)) }
            .map { it to goals.progress(it, month, today) }
            .filter { it.second.status != GoalProgress.Status.NOT_STARTED && it.second.status != GoalProgress.Status.NO_HABITS }

    fun isDone(habit: HabitEntity, day: LocalDate = selected): Boolean =
        checks.any { it.habitId == habit.id && it.date == day }

    /** Sprint 7: every habit of the day done (the gold ring). */
    fun isPerfect(day: LocalDate): Boolean = !day.isAfter(today) && HabitProgress.fraction(day, habits, checks) == 1f

    fun inGoal(habit: HabitEntity): Boolean = goals.links.any { it.habitId == habit.id }
}

/** Sprint 4: habits of this phone, the month grid and the day being marked. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HabitsViewModel @Inject constructor(
    private val dao: HabitDao,
    private val goalDao: GoalDao,
    goalsData: GoalsData,
    settings: com.sincronia.app.data.settings.SettingsRepository,
    account: com.sincronia.app.data.ActiveAccount,
) : ViewModel() {
    private val today = LocalDate.now()
    private val month = MutableStateFlow(YearMonth.from(today))
    private val selected = MutableStateFlow(today)

    // Sprint 7: yesterday may be in the month before (on day 1), and it can still be marked.
    // Sprint 8: the streak may reach back before the month shown, so the checks start at the XP start too.
    private val xpStart = account.id.flatMapLatest { settings.levelPrefs(it) }.map { it.xpStart }.distinctUntilChanged()
    private val checks = combine(month, xpStart) { m, s -> m to s }.flatMapLatest { (m, s) ->
        dao.observeChecks(listOfNotNull(m.atDay(1), today.minusDays(1), s).min(), maxOf(m.atEndOfMonth(), today))
    }

    val uiState: StateFlow<HabitsUiState> =
        combine(combine(month, selected) { m, d -> m to d }, dao.observeHabits(), checks, goalsData.snapshot(today), xpStart) { (m, day), habits, done, goals, start ->
            HabitsUiState(today, m, day, habits, done, goals, loaded = true, xpStart = start)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitsUiState(today))

    fun previousMonth() = showMonth(month.value.minusMonths(1))

    fun nextMonth() {
        if (month.value < YearMonth.from(today)) showMonth(month.value.plusMonths(1))
    }

    /** The selected day follows the month: today in the current month, the last day in a past one. */
    private fun showMonth(target: YearMonth) {
        month.value = target
        selected.value = if (target == YearMonth.from(today)) today else target.atEndOfMonth()
    }

    /** Future days cannot be selected; locked days can, to see them (read only). */
    fun select(day: LocalDate) {
        if (!day.isAfter(today)) selected.value = day
    }

    /** Sprint 7: marking only works on today and yesterday (the day is the deadline, plus one day). */
    fun setDone(habit: HabitEntity, done: Boolean) {
        val day = selected.value
        if (!HabitLock.canEdit(day, today)) return
        viewModelScope.launch {
            if (done) dao.check(HabitCheckEntity(habit.id, day)) else dao.uncheck(habit.id, day)
        }
    }

    /** Sprint 7: saves the "esqueceu de anotar algum hábito ontem?" dialog: [done] are the habits done on [day]. */
    fun saveDay(day: LocalDate, done: Set<Long>) {
        if (!HabitLock.canEdit(day, today)) return
        val state = uiState.value
        viewModelScope.launch {
            HabitProgress.activeOn(day, state.habits).forEach { habit ->
                val was = state.isDone(habit, day)
                val now = habit.id in done
                if (now && !was) dao.check(HabitCheckEntity(habit.id, day))
                if (!now && was) dao.uncheck(habit.id, day)
            }
        }
    }

    /** A new habit counts from today on, so the days before it keep their green. */
    /** Sprint 10: [onCreated] gets the new habit (with its id), to attach it to a goal right after. */
    fun add(name: String, onCreated: (HabitEntity) -> Unit = {}) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val habit = HabitEntity(name = clean, createdOn = today, position = dao.nextPosition())
            onCreated(habit.copy(id = dao.insert(habit)))
        }
    }

    fun rename(habit: HabitEntity, name: String) {
        val clean = name.trim()
        if (clean.isEmpty() || clean == habit.name) return
        viewModelScope.launch { dao.update(habit.copy(name = clean)) }
    }

    /** Sprint 7: "Anexar a uma meta…" from the habit menu; a new attachment starts with the default target. */
    fun setAttached(habit: HabitEntity, goal: GoalEntity, attached: Boolean) {
        viewModelScope.launch {
            if (attached) goalDao.link(GoalHabitEntity(goal.id, habit.id, GoalProgress.DEFAULT_TARGET))
            else goalDao.unlink(goal.id, habit.id)
        }
    }

    fun delete(habit: HabitEntity) {
        viewModelScope.launch { dao.delete(habit.id) }
    }
}
