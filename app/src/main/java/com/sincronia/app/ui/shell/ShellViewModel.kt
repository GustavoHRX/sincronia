package com.sincronia.app.ui.shell

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sincronia.app.core.auth.AccountStore
import com.sincronia.app.data.profile.ProfilePhotoLoader
import com.sincronia.app.data.settings.AppMode
import com.sincronia.app.data.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Sprint 3: state of the top bar (current mode and the profile avatar). */
@HiltViewModel
class ShellViewModel @Inject constructor(
    accounts: AccountStore,
    private val settings: SettingsRepository,
    photoLoader: ProfilePhotoLoader,
) : ViewModel() {
    /** Null until the saved mode is read, so the app does not flash the wrong mode on start. */
    val mode: StateFlow<AppMode?> = settings.appMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Name (or e-mail) used for the initial when there is no photo; null in the demo. */
    val profileName: StateFlow<String?> = accounts.account.map { it?.displayName ?: it?.email }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val photo: StateFlow<Bitmap?> = accounts.account.map { it?.photoUrl }.distinctUntilChanged()
        .map { photoLoader.load(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setMode(mode: AppMode) {
        viewModelScope.launch { settings.setAppMode(mode) }
    }
}
