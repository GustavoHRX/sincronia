package com.sincronia.app.ui.agenda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sincronia.app.core.database.EventEntity
import com.sincronia.app.core.database.ImportantDao
import com.sincronia.app.core.database.TaskEntity
import com.sincronia.app.data.ActiveAccount
import com.sincronia.app.data.calendar.EventRepository
import com.sincronia.app.data.edit.EditRepository
import com.sincronia.app.data.mergeAccounts
import com.sincronia.app.data.tasks.TaskRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AgendaUiState(
    val selected: LocalDate = LocalDate.now(),
    val today: LocalDate = LocalDate.now(),
    val events: List<EventEntity> = emptyList(),
    val tasks: List<TaskEntity> = emptyList(),
    /** Sprint 10: events and tasks of the month shown, for the rings and dots of the calendar. */
    val monthEvents: List<EventEntity> = emptyList(),
    val monthTasks: List<TaskEntity> = emptyList(),
    /** Sprint 10: keys ([AgendaMonth.key]) of the events marked as "Dia importante". */
    val important: Set<String> = emptySet(),
    val loading: Boolean = true,
    /** ARGB per account (Sprint 2). */
    val colors: Map<String, Long> = emptyMap(),
) {
    val month: YearMonth get() = YearMonth.from(selected)

    /** Accounts with tasks due on each day of the month (one dot per account). */
    val taskDays: Map<String, Set<LocalDate>> get() =
        monthTasks.filter { it.dueDate != null }.groupBy { it.accountId }.mapValues { (_, list) -> list.mapNotNull { it.dueDate }.toSet() }

    fun level(day: LocalDate): Int = AgendaMonth.level(day, monthEvents, important)
    fun importantOn(day: LocalDate): List<EventEntity> = AgendaMonth.importantOn(day, monthEvents, important)
    fun isImportant(event: EventEntity): Boolean = AgendaMonth.key(event) in important
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class AgendaViewModel @Inject constructor(
    events: EventRepository,
    tasks: TaskRepository,
    activeAccount: ActiveAccount,
    private val edits: EditRepository,
    importantDao: ImportantDao,
) : ViewModel() {
    private val selected = MutableStateFlow(LocalDate.now())
    private val selection = combine(activeAccount.ids, selected) { accountIds, date -> accountIds to date }
    private val dayEvents = selection.flatMapLatest { (account, date) -> events.day(account, date) }
    private val dayTasks = selection.flatMapLatest { (account, date) -> tasks.day(account, date) }
    private val monthSelection = combine(activeAccount.ids, selected.map { YearMonth.from(it) }.distinctUntilChanged()) { ids, month -> ids to month }
    private val monthEvents = monthSelection.flatMapLatest { (ids, month) -> events.range(ids, month.atDay(1), month.plusMonths(1).atDay(1)) }
    private val monthTasks = monthSelection.flatMapLatest { (ids, month) -> tasks.range(ids, month.atDay(1), month.plusMonths(1).atDay(1)) }
    private val important = activeAccount.ids.flatMapLatest { ids ->
        if (ids.isEmpty()) flowOf(emptySet()) else ids.mergeAccounts { account ->
            importantDao.observe(account).map { list -> list.map { AgendaMonth.key(account, it) } }
        }.map { it.toSet() }
    }
    private val month = combine(monthEvents, monthTasks, important) { e, t, i -> Triple(e, t, i) }

    val uiState: StateFlow<AgendaUiState> = combine(selected, dayEvents, dayTasks, month, activeAccount.colors) { date, e, t, (monthE, monthT, marks), colors ->
        AgendaUiState(date, LocalDate.now(), e, t, monthE, monthT, marks, loading = false, colors = colors)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AgendaUiState())

    fun select(date: LocalDate) { selected.value = date }

    /** Sprint 10: the arrows and the swipe change the month; today when landing on the current month, else day 1. */
    fun moveMonth(months: Long) {
        val target = YearMonth.from(selected.value).plusMonths(months)
        val today = LocalDate.now()
        selected.value = if (target == YearMonth.from(today)) today else target.atDay(1)
    }

    fun setCompleted(task: TaskEntity, completed: Boolean) {
        viewModelScope.launch { edits.setCompleted(task, completed) }
    }
}
