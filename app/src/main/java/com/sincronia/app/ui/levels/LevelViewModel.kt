package com.sincronia.app.ui.levels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Sprint 8: level, XP, prestige and themes, for every screen that shows them. */
@HiltViewModel
class LevelViewModel @Inject constructor(private val repository: XpRepository) : ViewModel() {
    val state: StateFlow<LevelState?> = repository.state()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Sprint 8 (part 3): task localId to its XP (5 or 10), for the badge on the task cards. */
    val taskValues: StateFlow<Map<String, Int>> = repository.taskValues()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    init {
        // Banks the locked days now and again whenever the completed tasks change (a sync can bring old ones).
        viewModelScope.launch { repository.completedTasksChanged().collect { repository.bank() } }
    }

    fun prestige(onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch { onDone(repository.prestige()) }
    }

    fun useSkin(skin: AppSkin) {
        viewModelScope.launch { repository.useSkin(skin) }
    }

    fun markSeen(level: Int, prestiges: Int) {
        viewModelScope.launch { repository.markSeen(level, prestiges) }
    }

    fun setCelebrationSound(on: Boolean) {
        viewModelScope.launch { repository.setCelebrationSound(on) }
    }
}
