package com.sincronia.app.ui.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sincronia.app.core.database.GoalDao
import com.sincronia.app.core.database.GoalEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GoalsUiState(
    val today: LocalDate = LocalDate.now(),
    val month: YearMonth = YearMonth.from(today),
    val data: GoalsSnapshot = GoalsSnapshot(),
    val loaded: Boolean = false,
) {
    val canGoForward: Boolean get() = month < YearMonth.from(today)

    private val shown: List<Pair<GoalEntity, GoalProgress.Progress>>
        get() = data.goals.filter { GoalProgress.shownIn(it, month, YearMonth.from(today)) }
            .map { it to data.progress(it, month, today) }

    /** Goals still counting (and monthly goals whose month ended below the target). */
    val active get() = shown.filter { !it.first.archived && it.second.status != GoalProgress.Status.MET }
    val met get() = shown.filter { !it.first.archived && it.second.status == GoalProgress.Status.MET }
    val archived get() = data.goals.filter { it.archived }.map { it to data.progress(it, month, today) }
}

/** Sprint 7: the Metas mode, a list of goals with their progress in the month shown. */
@HiltViewModel
class GoalsViewModel @Inject constructor(data: GoalsData, private val dao: GoalDao) : ViewModel() {
    private val today = LocalDate.now()
    private val month = MutableStateFlow(YearMonth.from(today))

    val uiState: StateFlow<GoalsUiState> = combine(month, data.snapshot(today)) { m, snapshot ->
        GoalsUiState(today, m, snapshot, loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GoalsUiState(today))

    fun previousMonth() { month.value = month.value.minusMonths(1) }

    fun nextMonth() {
        if (month.value < YearMonth.from(today)) month.value = month.value.plusMonths(1)
    }

    fun setArchived(goal: GoalEntity, archived: Boolean) {
        viewModelScope.launch { dao.update(goal.copy(archived = archived)) }
    }
}
