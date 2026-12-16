package com.sincronia.app.ui.goals

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sincronia.app.core.database.GoalDao
import com.sincronia.app.core.database.GoalEntity
import com.sincronia.app.core.database.GoalHabitEntity
import com.sincronia.app.core.database.HabitDao
import com.sincronia.app.core.database.HabitEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GoalEditorState(
    val loading: Boolean = true,
    val goal: GoalEntity? = null,
    val title: String = "",
    val period: GoalPeriod = GoalPeriod.MONTHLY,
    val habits: List<HabitEntity> = emptyList(),
    /** Attached habits and the target of each, in times. */
    val targets: Map<Long, Int> = emptyMap(),
    val closed: Boolean = false,
) {
    val isNew: Boolean get() = goal == null
    val canSave: Boolean get() = title.isNotBlank() && targets.isNotEmpty()
}

/**
 * Sprint 7: creates or edits a goal: name, the habits that count (attach and detach happen here, each with
 * its own target) and the period. Argument `id` edits an existing goal; `habit` starts a new goal with that
 * habit already attached ("Nova meta com este hábito", from the habit menu).
 */
@HiltViewModel
class GoalEditorViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val goals: GoalDao,
    private val habits: HabitDao,
) : ViewModel() {
    private val goalId: Long? = handle.get<String>("id")?.toLongOrNull()
    private val habitId: Long? = handle.get<String>("habit")?.toLongOrNull()
    private val _state = MutableStateFlow(GoalEditorState())
    val state: StateFlow<GoalEditorState> = _state

    init {
        viewModelScope.launch {
            val all = habits.habits()
            val goal = goalId?.let { goals.goal(it) }
            val targets = if (goal != null) goals.links(goal.id).associate { it.habitId to it.targetCount }
                else habitId?.takeIf { id -> all.any { it.id == id } }?.let { mapOf(it to GoalProgress.DEFAULT_TARGET) }.orEmpty()
            _state.value = GoalEditorState(
                loading = false, goal = goal, title = goal?.title.orEmpty(),
                period = goal?.let(GoalPeriod::of) ?: GoalPeriod.MONTHLY, habits = all, targets = targets,
            )
        }
    }

    fun setTitle(value: String) = _state.update { it.copy(title = value.take(60)) }
    fun setPeriod(value: GoalPeriod) = _state.update { it.copy(period = value) }

    fun setAttached(habit: HabitEntity, attached: Boolean) = _state.update {
        it.copy(targets = if (attached) it.targets + (habit.id to (it.targets[habit.id] ?: GoalProgress.DEFAULT_TARGET))
            else it.targets - habit.id)
    }

    fun changeTarget(habit: HabitEntity, delta: Int) = _state.update { s ->
        val current = s.targets[habit.id] ?: return@update s
        s.copy(targets = s.targets + (habit.id to GoalProgress.clampTarget(current + delta)))
    }

    /** A new goal counts from today; an existing one keeps its start, so a higher target reopens it. */
    fun save() {
        val s = _state.value
        if (!s.canSave) return
        viewModelScope.launch {
            val goal = (s.goal ?: GoalEntity(title = "", period = s.period.name, startDate = LocalDate.now(), position = 0))
                .copy(title = s.title.trim(), period = s.period.name)
            goals.save(goal, s.targets.map { (habit, target) -> GoalHabitEntity(goal.id, habit, target) })
            _state.update { it.copy(closed = true) }
        }
    }

    fun setArchived(archived: Boolean) {
        val goal = _state.value.goal ?: return
        viewModelScope.launch {
            goals.update(goal.copy(archived = archived))
            _state.update { it.copy(closed = true) }
        }
    }

    fun delete() {
        val goal = _state.value.goal ?: return
        viewModelScope.launch {
            goals.delete(goal.id)
            _state.update { it.copy(closed = true) }
        }
    }
}
