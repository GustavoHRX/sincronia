package com.sincronia.app.ui.tasks

import com.sincronia.app.data.ActiveAccount
import com.sincronia.app.data.edit.EditRepository
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sincronia.app.core.database.TaskEntity
import com.sincronia.app.core.database.TaskListEntity
import com.sincronia.app.data.tasks.TaskRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

data class TasksUiState(
    val lists: List<TaskListEntity> = emptyList(),
    val selectedListId: String? = null,
    val tasks: List<TaskEntity> = emptyList(),
    val loading: Boolean = true,
    /** ARGB per account (Sprint 2). */
    val colors: Map<String, Long> = emptyMap(),
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class TasksViewModel @Inject constructor(
    repository: TaskRepository,
    activeAccount: ActiveAccount,
    private val edits: EditRepository,
) : ViewModel() {
    private val selected = MutableStateFlow<String?>(null)
    private val lists = activeAccount.ids.flatMapLatest { repository.lists(it) }
    // Lists of every account (Sprint 2); a list belongs to one account, so its tasks come from that account.
    private val selectedList = combine(lists, selected) { available, choice ->
        available.firstOrNull { it.googleId == choice } ?: available.firstOrNull()
    }
    private val tasks = selectedList.flatMapLatest { list ->
        if (list == null) flowOf(emptyList()) else repository.list(list.accountId, list.googleId)
    }
    val uiState: StateFlow<TasksUiState> = combine(lists, selectedList, tasks, activeAccount.colors) { available, choice, items, colors ->
        TasksUiState(available, choice?.googleId, items, loading = false, colors = colors)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TasksUiState())

    fun selectList(id: String) { selected.value = id }
    fun setCompleted(task: TaskEntity, completed: Boolean) {
        viewModelScope.launch { edits.setCompleted(task, completed) }
    }
}
