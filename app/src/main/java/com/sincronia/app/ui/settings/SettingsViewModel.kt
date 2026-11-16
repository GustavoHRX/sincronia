package com.sincronia.app.ui.settings

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import com.sincronia.app.alarm.AndroidAlarmClock
import com.sincronia.app.core.alarm.AlarmScheduler
import com.sincronia.app.core.auth.AccountSlots
import com.sincronia.app.core.auth.AccountStore
import com.sincronia.app.core.auth.AuthorizationOutcome
import com.sincronia.app.core.auth.GoogleAuthManager
import com.sincronia.app.core.auth.SignInResult
import com.sincronia.app.core.auth.AuthState
import com.sincronia.app.core.log.AppLogger
import com.sincronia.app.core.log.DiagnosticsExporter
import com.sincronia.app.data.AccountSession
import com.sincronia.app.data.ActiveAccount
import com.sincronia.app.data.demo.DemoPreferences
import com.sincronia.app.data.settings.AppSettings
import com.sincronia.app.data.settings.SettingsRepository
import com.sincronia.app.data.sync.SyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.URL
import java.time.Instant
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AccountUi(
    val name: String? = null,
    val email: String? = null,
    val photoUrl: String? = null,
    val demo: Boolean = false,
    val needsReauth: Boolean = false,
)

/** One connected account in Ajustes; [color] is the ARGB of its fixed slot. */
data class ConnectedAccountUi(val accountId: String, val slot: Int, val email: String, val name: String?, val color: Long, val needsReauth: Boolean)

enum class AddAccountMessage { NONE, CANCELLED, NO_ACCOUNT, TOO_MANY, MISSING_SCOPES, FAILED, ADDED }

/** "Adicionar conta Google" (Sprint 2): [consent] is opened by the screen, like in the onboarding. */
data class AddAccountState(
    val busy: Boolean = false,
    val consent: PendingIntent? = null,
    val message: AddAccountMessage = AddAccountMessage.NONE,
)

data class SettingsUiState(
    val account: AccountUi = AccountUi(),
    val settings: AppSettings = AppSettings(),
    val lastSyncAt: Instant? = null,
    /** RUNNING, ENQUEUED (waiting for internet) or null. */
    val syncState: WorkInfo.State? = null,
    val disconnecting: Boolean = false,
    val exporting: Boolean = false,
    val accounts: List<ConnectedAccountUi> = emptyList(),
    val addAccount: AddAccountState = AddAccountState(),
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    accounts: AccountStore,
    demo: DemoPreferences,
    private val settingsRepository: SettingsRepository,
    private val activeAccount: ActiveAccount,
    private val alarms: AlarmScheduler,
    private val session: AccountSession,
    private val clock: AndroidAlarmClock,
    private val diagnostics: DiagnosticsExporter,
    private val logger: AppLogger,
    private val auth: GoogleAuthManager,
) : ViewModel() {
    private val addAccount = MutableStateFlow(AddAccountState())
    private val connected = accounts.accounts.map { list ->
        list.map { ConnectedAccountUi(it.accountId, it.slot, it.email, it.displayName, AccountSlots.color(it.slot), it.authState == AuthState.NEEDS_REAUTH) }
    }
    private val disconnecting = MutableStateFlow(false)
    private val exporting = MutableStateFlow(false)
    private val shareChannel = Channel<Uri>(Channel.BUFFERED)

    /** content:// URI of a diagnostics file ready for the share sheet. */
    val shareRequests = shareChannel.receiveAsFlow()

    private val accountUi = combine(accounts.account, demo.enabled) { account, isDemo ->
        AccountUi(account?.displayName, account?.email, account?.photoUrl, isDemo, account?.authState == AuthState.NEEDS_REAUTH)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        accountUi,
        settingsRepository.settings,
        settingsRepository.lastSyncAt,
        SyncScheduler.manualSyncState(context),
        combine(disconnecting, exporting, connected, addAccount) { d, e, list, add -> Busy(d, e, list, add) },
    ) { account, settings, lastSync, syncState, busy ->
        SettingsUiState(account, settings, lastSync, syncState, busy.disconnecting, busy.exporting, busy.accounts, busy.add)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    private data class Busy(val disconnecting: Boolean, val exporting: Boolean, val accounts: List<ConnectedAccountUi>, val add: AddAccountState)

    /** Sign in with one more Google account (up to 3), then authorize it. */
    fun addAccount(activity: Activity) {
        if (addAccount.value.busy) return
        addAccount.value = AddAccountState(busy = true)
        viewModelScope.launch {
            when (val result = auth.signIn(activity)) {
                is SignInResult.Success -> applyAuthorization(auth.authorize(result.accountId))
                SignInResult.TooManyAccounts -> addAccount.value = AddAccountState(message = AddAccountMessage.TOO_MANY)
                SignInResult.Cancelled -> addAccount.value = AddAccountState(message = AddAccountMessage.CANCELLED)
                SignInResult.NoGoogleAccount -> addAccount.value = AddAccountState(message = AddAccountMessage.NO_ACCOUNT)
                SignInResult.Failed -> addAccount.value = AddAccountState(message = AddAccountMessage.FAILED)
            }
        }
    }

    fun addAccountConsentLaunched() = addAccount.update { it.copy(consent = null) }

    fun onAddAccountConsent(data: Intent?) {
        viewModelScope.launch { applyAuthorization(auth.onConsentResult(data)) }
    }

    private fun applyAuthorization(outcome: AuthorizationOutcome) {
        addAccount.value = when (outcome) {
            is AuthorizationOutcome.Authorized -> {
                SyncScheduler.enqueue(context)
                logger.i(TAG, "Account added")
                AddAccountState(message = AddAccountMessage.ADDED)
            }
            is AuthorizationOutcome.NeedsConsent -> AddAccountState(busy = true, consent = outcome.pendingIntent)
            is AuthorizationOutcome.MissingScopes -> AddAccountState(message = AddAccountMessage.MISSING_SCOPES)
            AuthorizationOutcome.SignedOut, AuthorizationOutcome.Failed -> AddAccountState(message = AddAccountMessage.FAILED)
        }
    }

    /** Google profile photo, loaded once per URL; null shows the initial instead. */
    val photo: StateFlow<Bitmap?> = accounts.account.map { it?.photoUrl }.distinctUntilChanged().map { url ->
        url?.let { loadPhoto(it) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private suspend fun loadPhoto(url: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            (URL(url).openConnection().apply { connectTimeout = 5_000; readTimeout = 5_000 }).getInputStream()
                .use(BitmapFactory::decodeStream)
        }.onFailure { logger.w(TAG, "Profile photo not loaded", it) }.getOrNull()
    }

    fun setNewEventAlarm(minutes: Int) = save { it.copy(newEventAlarmMinutes = minutes) }

    fun setSnooze(minutes: Int) = save { it.copy(snoozeMinutes = minutes) }

    /** The daily summary is an alarm: reschedule right away (M6, "valem no próximo alarme"). */
    fun setDailyReminder(enabled: Boolean) = save(rescheduleAlarms = true) { it.copy(dailyReminderEnabled = enabled) }

    fun setDailyReminderTime(time: LocalTime) = save(rescheduleAlarms = true) {
        it.copy(dailyReminderEnabled = true, dailyReminderTime = time)
    }

    /** Null = the phone's default alarm sound. */
    fun setAlarmSound(uri: String?) = save { it.copy(alarmSoundUri = uri) }

    fun setSyncInterval(minutes: Int) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(syncIntervalMinutes = minutes) }
            SyncScheduler.schedulePeriodic(context, minutes.toLong())
            logger.i(TAG, "Sync interval $minutes min")
        }
    }

    fun syncNow() = SyncScheduler.enqueue(context)

    private fun save(rescheduleAlarms: Boolean = false, change: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            settingsRepository.update(change)
            if (rescheduleAlarms) alarms.rescheduleAll(activeAccount.all())
        }
    }

    fun exportDiagnostics() {
        if (exporting.value) return
        exporting.value = true
        viewModelScope.launch {
            try {
                shareChannel.send(diagnostics.export())
                logger.i(TAG, "Diagnostics exported")
            } catch (e: java.io.IOException) {
                logger.e(TAG, "Diagnostics export failed", e)
            } catch (e: IllegalArgumentException) {
                logger.e(TAG, "Diagnostics export failed", e)
            } finally {
                exporting.value = false
            }
        }
    }

    /** Debug "Testar alarme em 10 s" (spec 8, M5). */
    fun testAlarm(): Boolean = clock.scheduleTest()

    /** [accountId] null = everything (demo or the old single button); otherwise only that account (Sprint 2). */
    fun disconnect(accountId: String? = null) {
        if (disconnecting.value) return
        disconnecting.value = true
        viewModelScope.launch {
            try {
                if (accountId == null) session.disconnect() else session.disconnect(accountId)
            } finally {
                disconnecting.value = false
            }
        }
    }

    private companion object {
        const val TAG = "Settings"
    }
}
