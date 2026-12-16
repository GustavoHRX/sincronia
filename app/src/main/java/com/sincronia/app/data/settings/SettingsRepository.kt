package com.sincronia.app.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Defaults from the M5 row of spec 8, edited by the F10 screen (M6). */
data class AppSettings(
    val newEventAlarmMinutes: Int = 10,
    val dailyReminderEnabled: Boolean = false,
    val dailyReminderTime: LocalTime = LocalTime.of(9, 0),
    val snoozeMinutes: Int = 10,
    val syncIntervalMinutes: Int = 30,
    /** Ringtone picked in Ajustes; null = the phone's default alarm sound. */
    val alarmSoundUri: String? = null,
) {
    companion object {
        val NEW_EVENT_ALARM_OPTIONS = listOf(0, 5, 10, 15, 30, 60)
        val SNOOZE_OPTIONS = listOf(5, 10, 15)
        val SYNC_INTERVAL_OPTIONS = listOf(15, 30, 60)
    }
}

/**
 * Sprint 3: the app has modes (two in Sprint 3, three since Sprint 7), each with its own space. The mode name is the title of the top bar,
 * and the app opens in the last mode used.
 */
enum class AppMode {
    AGENDA,
    HABITS,

    /** Sprint 7: the goals, attached to habits. */
    GOALS;

    /** Sprint 7: the next mode when dragging the title to the left (no wrap: Metas is the last one). */
    val next: AppMode? get() = entries.getOrNull(ordinal + 1)

    /** The previous mode when dragging the title to the right (no wrap: Agenda is the first one). */
    val previous: AppMode? get() = entries.getOrNull(ordinal - 1)

    /** A tap on the title cycles Agenda → Hábitos → Metas → Agenda. */
    val cycled: AppMode get() = entries[(ordinal + 1) % entries.size]

    companion object {
        /** Unknown or missing values (first run, older versions) open the agenda, as before Sprint 3. */
        fun fromKey(key: String?): AppMode = entries.firstOrNull { it.name == key } ?: AGENDA
    }
}

private val Context.settingsDataStore by preferencesDataStore("settings")

@Singleton
class SettingsRepository @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val newEventAlarm = intPreferencesKey("new_event_alarm_minutes")
    private val dailyEnabled = booleanPreferencesKey("daily_reminder_enabled")
    private val dailyTime = stringPreferencesKey("daily_reminder_time")
    private val snooze = intPreferencesKey("snooze_minutes")
    private val syncInterval = intPreferencesKey("sync_interval_minutes")
    private val alarmSound = stringPreferencesKey("alarm_sound_uri")
    private val permissionsSeen = booleanPreferencesKey("permissions_seen")
    private val lastSync = stringPreferencesKey("last_sync_at")
    private val lastSyncFailed = booleanPreferencesKey("last_sync_failed")
    private val appModeKey = stringPreferencesKey("app_mode")

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { p ->
        val d = AppSettings()
        AppSettings(
            newEventAlarmMinutes = p[newEventAlarm] ?: d.newEventAlarmMinutes,
            dailyReminderEnabled = p[dailyEnabled] ?: d.dailyReminderEnabled,
            dailyReminderTime = p[dailyTime]?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: d.dailyReminderTime,
            snoozeMinutes = p[snooze] ?: d.snoozeMinutes,
            syncIntervalMinutes = p[syncInterval] ?: d.syncIntervalMinutes,
            alarmSoundUri = p[alarmSound],
        )
    }

    suspend fun current(): AppSettings = settings.first()

    /** Onboarding step "Permissões" already shown (spec 7.5). */
    val permissionsStepSeen: Flow<Boolean> = context.settingsDataStore.data.map { it[permissionsSeen] ?: false }

    suspend fun markPermissionsSeen() {
        context.settingsDataStore.edit { it[permissionsSeen] = true }
    }

    /** End of the last sync that reached Google (or the demo sources) without error. */
    val lastSyncAt: Flow<Instant?> = context.settingsDataStore.data.map { p ->
        p[lastSync]?.let { runCatching { Instant.parse(it) }.getOrNull() }
    }

    suspend fun markSynced(at: Instant) {
        context.settingsDataStore.edit {
            it[lastSync] = at.toString()
            it.remove(lastSyncFailed)
        }
    }

    /** M7: the last sync attempt ended in an error (offline, Google down); cleared by the next success. */
    val syncFailed: Flow<Boolean> = context.settingsDataStore.data.map { it[lastSyncFailed] ?: false }

    suspend fun markSyncFailed() {
        context.settingsDataStore.edit { it[lastSyncFailed] = true }
    }

    /** Sprint 3: Agenda or Hábitos, chosen in the top bar. */
    val appMode: Flow<AppMode> = context.settingsDataStore.data.map { AppMode.fromKey(it[appModeKey]) }

    suspend fun setAppMode(mode: AppMode) {
        context.settingsDataStore.edit { it[appModeKey] = mode.name }
    }

    // Sprint 8: levels. Kept with the other settings, so a full disconnect wipes them too. The XP part is kept
    // per account (Google `sub`, or "demo"): another account on the phone starts its own levels (decision of 12/12).
    private fun xpStartKey(owner: String) = stringPreferencesKey("xp_start_$owner")
    private fun prestigesKey(owner: String) = intPreferencesKey("prestiges_$owner")
    private fun xpBankedKey(owner: String) = stringPreferencesKey("xp_banked_until_$owner")
    private fun seenLevelKey(owner: String) = intPreferencesKey("seen_level_$owner")
    private fun seenPrestigesKey(owner: String) = intPreferencesKey("seen_prestiges_$owner")
    private val skinKey = stringPreferencesKey("skin")
    private val celebrationSoundKey = booleanPreferencesKey("celebration_sound")

    /** Sprint 8: everything the levels keep for [owner], read together. */
    data class LevelPrefs(
        /** Day the XP started; days before it are legacy (no XP). Null until the levels first run. */
        val xpStart: LocalDate? = null,
        val prestiges: Int = 0,
        val skin: String? = null,
        /** Last day whose XP is already in `xp_ledger` (locked days). */
        val bankedUntil: LocalDate? = null,
        val seenLevel: Int = 0,
        val seenPrestiges: Int = 0,
        val celebrationSound: Boolean = true,
    )

    fun levelPrefs(owner: String): Flow<LevelPrefs> = context.settingsDataStore.data.map { p ->
        LevelPrefs(
            xpStart = p[xpStartKey(owner)]?.let(LocalDate::parse),
            prestiges = p[prestigesKey(owner)] ?: 0,
            skin = p[skinKey],
            bankedUntil = p[xpBankedKey(owner)]?.let(LocalDate::parse),
            seenLevel = p[seenLevelKey(owner)] ?: 0,
            seenPrestiges = p[seenPrestigesKey(owner)] ?: 0,
            celebrationSound = p[celebrationSoundKey] ?: true,
        )
    }

    suspend fun setXpStart(owner: String, day: LocalDate) { context.settingsDataStore.edit { it[xpStartKey(owner)] = day.toString() } }
    suspend fun setBankedUntil(owner: String, day: LocalDate) { context.settingsDataStore.edit { it[xpBankedKey(owner)] = day.toString() } }
    suspend fun setPrestiges(owner: String, value: Int) { context.settingsDataStore.edit { it[prestigesKey(owner)] = value } }
    suspend fun setSkin(name: String) { context.settingsDataStore.edit { it[skinKey] = name } }
    suspend fun setSeen(owner: String, level: Int, prestiges: Int) {
        context.settingsDataStore.edit { it[seenLevelKey(owner)] = level; it[seenPrestigesKey(owner)] = prestiges }
    }
    suspend fun setCelebrationSound(on: Boolean) { context.settingsDataStore.edit { it[celebrationSoundKey] = on } }

    suspend fun update(change: (AppSettings) -> AppSettings) {
        val next = change(current())
        context.settingsDataStore.edit {
            it[newEventAlarm] = next.newEventAlarmMinutes
            it[dailyEnabled] = next.dailyReminderEnabled
            it[dailyTime] = next.dailyReminderTime.toString()
            it[snooze] = next.snoozeMinutes
            it[syncInterval] = next.syncIntervalMinutes
            if (next.alarmSoundUri != null) it[alarmSound] = next.alarmSoundUri else it.remove(alarmSound)
        }
    }

    suspend fun clear() {
        context.settingsDataStore.edit { it.clear() }
    }
}
