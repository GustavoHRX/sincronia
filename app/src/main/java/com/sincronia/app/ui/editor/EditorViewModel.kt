package com.sincronia.app.ui.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sincronia.app.core.database.AppDatabase
import com.sincronia.app.core.database.EventEntity
import com.sincronia.app.core.database.TaskEntity
import com.sincronia.app.core.database.TaskListEntity
import com.sincronia.app.data.ActiveAccount
import com.sincronia.app.core.alarm.AlarmMode
import com.sincronia.app.core.auth.AccountSlots
import com.sincronia.app.core.auth.AccountStore
import com.sincronia.app.core.alarm.ReminderOffset
import com.sincronia.app.data.edit.EditPolicy
import com.sincronia.app.data.settings.SettingsRepository
import com.sincronia.app.data.edit.EditRepository
import com.sincronia.app.data.edit.ItemType
import com.sincronia.app.data.edit.ReadOnlyReason
import com.sincronia.app.data.edit.SyncRequester
import com.sincronia.app.data.sync.OutboxProcessor
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

enum class EditorMessage { NONE, TITLE_REQUIRED, END_BEFORE_START, OFFLINE, PAST_ALARM }

data class EditorState(
    val loading: Boolean = true,
    val isNew: Boolean = true,
    val type: String = ItemType.EVENT,
    val title: String = "",
    val notes: String = "",
    val location: String = "",
    val allDay: Boolean = false,
    val date: LocalDate = LocalDate.now(),
    val endDate: LocalDate = LocalDate.now(),
    val start: LocalTime = LocalTime.of(9, 0),
    val end: LocalTime = LocalTime.of(10, 0),
    val hasDueDate: Boolean = true,
    val listId: String? = null,
    val lists: List<TaskListEntity> = emptyList(),
    /** Google reminders: the calendar default, or [reminders] (minutes before; empty = none, max 5). */
    val reminderUseDefault: Boolean = true,
    val reminders: List<Int> = emptyList(),
    /** Popup minutes of the calendar default, shown next to "Padrão da agenda". */
    val defaultReminders: List<Int> = emptyList(),
    val readOnly: ReadOnlyReason? = null,
    /** Local alarm (spec 7.4): AUTO, OFFSET, TIME or OFF. */
    val alarmMode: String = AlarmMode.AUTO,
    val alarmOffset: Int = 10,
    val alarmTime: LocalTime = LocalTime.of(9, 0),
    val taskHasTime: Boolean = false,
    /** Recurring series of this occurrence, and whether its alarms are off as a whole. */
    val seriesId: String? = null,
    val seriesOff: Boolean = false,
    /** Sprint 10: "Dia importante" (local only, like the alarm; editable even when the event is read-only). */
    val important: Boolean = false,
    val failed: Boolean = false,
    val busy: Boolean = false,
    val message: EditorMessage = EditorMessage.NONE,
    val closed: Boolean = false,
    /** Sprint 2: accounts a new item can go to (shown only with two or more), and the chosen one. */
    val accounts: List<AccountOption> = emptyList(),
    val accountId: String = "",
)

/** One connected account in the editor's "Conta" field; [color] is the ARGB of its slot. */
data class AccountOption(val accountId: String, val label: String, val color: Long)

@HiltViewModel
class EditorViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val database: AppDatabase,
    private val edits: EditRepository,
    private val outbox: OutboxProcessor,
    private val sync: SyncRequester,
    private val activeAccount: ActiveAccount,
    private val settings: SettingsRepository,
    private val accountStore: AccountStore,
) : ViewModel() {
    private val zone = ZoneId.systemDefault()
    private val itemId: String? = handle.get<String>("id")?.takeIf { it.isNotBlank() }
    private var accountId = ""
    private var originalEvent: EventEntity? = null
    private var originalTask: TaskEntity? = null
    /** Times untouched keep the original instants (multi-day timed events stay intact). */
    private var timeTouched = false

    private val _state = MutableStateFlow(EditorState(
        type = handle.get<String>("type")?.takeIf { it.isNotBlank() } ?: ItemType.EVENT,
        date = handle.get<String>("date")?.takeIf { it.isNotBlank() }?.let(LocalDate::parse) ?: LocalDate.now(),
        listId = handle.get<String>("list")?.takeIf { it.isNotBlank() },
    ).let { it.copy(endDate = it.date) })
    val state: StateFlow<EditorState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            // Sprint 2: an existing item keeps its own account; a new one goes to the account of the list
            // it was created from (Tarefas), otherwise to the first account; the "Conta" field can change it.
            val ids = activeAccount.all()
            val listParam = _state.value.listId
            accountId = when {
                itemId == null -> listParam?.let { id -> ids.firstOrNull { acc -> database.taskListDao().all(acc).any { it.googleId == id } } }
                    ?: ids.firstOrNull()
                _state.value.type == ItemType.EVENT -> database.eventDao().byLocalIdAnyAccount(itemId)?.accountId
                else -> database.taskDao().byLocalIdAnyAccount(itemId)?.accountId
            } ?: activeAccount.id.first()
            if (itemId == null) {
                val options = accountStore.all().map { AccountOption(it.accountId, it.displayName ?: it.email, AccountSlots.color(it.slot)) }
                _state.update { it.copy(accounts = options.takeIf { list -> list.size > 1 }.orEmpty()) }
            }
            loadAccountData(keepList = true)
            if (itemId == null) {
                // New event: "10 min antes" by default, also sent to Google as its reminder (spec 7.4).
                // AUTO rings at that reminder and at any other one the user adds.
                val minutes = settings.current().newEventAlarmMinutes
                _state.update { it.copy(loading = false, reminderUseDefault = false, reminders = listOf(minutes),
                    alarmMode = AlarmMode.AUTO, alarmOffset = minutes) }
            } else if (_state.value.type == ItemType.EVENT) {
                database.eventDao().byLocalId(accountId, itemId)?.let(::loadEvent) ?: close()
            } else {
                database.taskDao().byLocalId(accountId, itemId)?.let(::loadTask) ?: close()
            }
            originalEvent?.recurringEventId?.let { series ->
                val off = edits.isSeriesAlarmOff(accountId, series)
                _state.update { it.copy(seriesId = series, seriesOff = off) }
            }
            if (_state.value.type == ItemType.EVENT && originalEvent != null) {
                val important = database.importantDao().isImportant(originalEvent!!.accountId, originalEvent!!.localId)
                _state.update { it.copy(important = important) }
            }
            itemId?.let { id ->
                database.alarmDao().forItem(accountId, _state.value.type, id)?.let { alarm ->
                    _state.update {
                        it.copy(alarmMode = alarm.mode, alarmOffset = alarm.offsetMinutes ?: it.alarmOffset,
                            alarmTime = alarm.localTime ?: it.alarmTime,
                            taskHasTime = alarm.itemType == ItemType.TASK && alarm.mode == AlarmMode.TIME)
                    }
                }
            }
            loadedAlarm = alarmFields(_state.value)
        }
    }

    private fun loadEvent(event: EventEntity) {
        originalEvent = event
        val start = event.startAt?.atZone(zone)
        val end = event.endAt?.atZone(zone)
        _state.update {
            it.copy(loading = false, isNew = false, title = event.title, notes = event.description.orEmpty(),
                location = event.location.orEmpty(), allDay = event.allDay,
                date = event.startDate ?: start?.toLocalDate() ?: it.date,
                endDate = event.endDate?.minusDays(1) ?: end?.toLocalDate() ?: it.date,
                start = start?.toLocalTime()?.withSecond(0)?.withNano(0) ?: it.start,
                end = end?.toLocalTime()?.withSecond(0)?.withNano(0) ?: it.end,
                reminderUseDefault = event.reminderUseDefault,
                reminders = if (event.reminderUseDefault) emptyList() else ReminderOffset.normalize(event.reminderMinutes),
                readOnly = EditPolicy.eventReadOnly(event), failed = event.syncState == "FAILED")
        }
    }

    private fun loadTask(task: TaskEntity) {
        originalTask = task
        _state.update {
            it.copy(loading = false, isNew = false, title = task.title, notes = task.notes.orEmpty(),
                hasDueDate = task.dueDate != null, date = task.dueDate ?: it.date, listId = task.taskListId,
                failed = task.syncState == "FAILED")
        }
    }

    /** Alarm fields as loaded: editing only the title of a past event must not warn about its alarm. */
    private var loadedAlarm: List<Any?>? = null
    private fun alarmFields(s: EditorState) = listOf(s.alarmMode, s.alarmOffset, s.alarmTime, s.taskHasTime, s.hasDueDate,
        s.date, s.allDay, s.reminderUseDefault, s.reminders)

    /** Task lists and default reminders of the current account; [keepList] keeps a list passed by the caller. */
    private suspend fun loadAccountData(keepList: Boolean) {
        val lists = database.taskListDao().all(accountId).sortedWith(compareByDescending<TaskListEntity> { it.isDefault }.thenBy { it.title })
        val defaults = database.syncMetaDao().value(accountId, "$accountId:calendar:primary:defaultReminders")
            ?.let { runCatching { Json.decodeFromString(ListSerializer(Int.serializer()), it) }.getOrNull() }.orEmpty()
        _state.update {
            val listId = it.listId?.takeIf { id -> keepList && lists.any { l -> l.googleId == id } } ?: lists.firstOrNull()?.googleId
            it.copy(accountId = accountId, lists = lists, listId = listId, defaultReminders = ReminderOffset.normalize(defaults))
        }
    }

    /** "Conta" of a new item (Sprint 2): its lists and calendar defaults follow the account. */
    fun selectAccount(id: String) {
        if (itemId != null || id == accountId) return
        accountId = id
        viewModelScope.launch { loadAccountData(keepList = false) }
    }

    fun edit(change: (EditorState) -> EditorState) = _state.update { change(it).copy(message = EditorMessage.NONE) }
    fun editTime(change: (EditorState) -> EditorState) { timeTouched = true; edit(change) }

    /** Leaving the calendar default starts from its reminders, so nothing changes until edited. */
    fun setReminderUseDefault(useDefault: Boolean) = edit {
        it.copy(reminderUseDefault = useDefault,
            reminders = if (!useDefault && it.reminders.isEmpty()) it.defaultReminders else it.reminders)
    }

    /** [index] null adds a reminder; a repeated value or a sixth reminder is ignored. */
    fun putReminder(index: Int?, minutes: Int) = edit {
        val list = it.reminders.toMutableList()
        if (index == null) list += minutes else list[index] = minutes
        it.copy(reminders = ReminderOffset.normalize(list))
    }

    fun removeReminder(index: Int) = edit { it.copy(reminders = it.reminders.filterIndexed { i, _ -> i != index }) }

    fun save() {
        val s = _state.value
        if (s.title.isBlank()) return _state.update { it.copy(message = EditorMessage.TITLE_REQUIRED) }
        if (s.type == ItemType.EVENT && s.allDay && s.endDate < s.date) {
            return _state.update { it.copy(message = EditorMessage.END_BEFORE_START) }
        }
        val changed = s.isNew || timeTouched || alarmFields(s) != loadedAlarm
        // Second "Salvar" right after the warning saves anyway (the message is still on screen).
        if (changed && s.message != EditorMessage.PAST_ALARM && PastAlarm.passed(s, eventStart(s), zone, Instant.now())) {
            return _state.update { it.copy(message = EditorMessage.PAST_ALARM) }
        }
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            if (s.type == ItemType.EVENT) saveEvent(s) else saveTask(s)
            close()
        }
    }

    private fun eventStart(s: EditorState): Instant? {
        val original = originalEvent
        return if (original != null && !timeTouched && s.allDay == original.allDay) original.startAt
        else if (s.allDay) null else s.date.atTime(s.start).atZone(zone).toInstant()
    }

    private suspend fun saveEvent(s: EditorState) {
        val base = originalEvent ?: EventEntity("", accountId, null, title = "")
        val reminders = if (s.reminderUseDefault) emptyList() else ReminderOffset.normalize(s.reminders)
        var event = base.copy(title = s.title.trim(), description = s.notes.ifBlank { null },
            location = s.location.ifBlank { null }, reminderUseDefault = s.reminderUseDefault, reminderMinutes = reminders)
        if (originalEvent == null || timeTouched || s.allDay != base.allDay) {
            event = if (s.allDay) {
                event.copy(allDay = true, startDate = s.date, endDate = s.endDate.plusDays(1), startAt = null, endAt = null)
            } else {
                val startAt = s.date.atTime(s.start).atZone(zone).toInstant()
                // An end at or before the start crosses midnight.
                val endDay = if (s.end <= s.start) s.date.plusDays(1) else s.date
                event.copy(allDay = false, startAt = startAt, endAt = endDay.atTime(s.end).atZone(zone).toInstant(),
                    startDate = null, endDate = null, timeZone = zone.id)
            }
        }
        val original = originalEvent
        val saved = if (original == null) edits.createEvent(event) else event.also { edits.updateEvent(original, it) }
        saveEventAlarm(saved, s)
    }

    private suspend fun saveEventAlarm(event: EventEntity, s: EditorState) {
        val mode = when {
            s.alarmMode == AlarmMode.TIME && !s.allDay -> AlarmMode.OFFSET
            s.alarmMode in setOf(AlarmMode.OFFSET, AlarmMode.AUTO) && s.allDay -> AlarmMode.OFF
            else -> s.alarmMode
        }
        s.seriesId?.let { edits.setSeriesAlarmOff(accountId, it, s.seriesOff) }
        // Sprint 10: the "Dia importante" mark lives only on this phone.
        if (s.important) database.importantDao().mark(com.sincronia.app.core.database.ImportantEventEntity(event.accountId, event.localId))
        else database.importantDao().unmark(event.accountId, event.localId)
        edits.setEventAlarm(event, mode, s.alarmOffset.takeIf { mode == AlarmMode.OFFSET },
            s.alarmTime.takeIf { mode == AlarmMode.TIME })
    }

    /** Read-only events keep the local alarm editable (spec 7.3). */
    fun saveAlarmOnly() {
        val event = originalEvent ?: return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            saveEventAlarm(event, _state.value)
            close()
        }
    }

    private suspend fun saveTask(s: EditorState) {
        val listId = s.listId ?: return
        val base = originalTask ?: TaskEntity("", accountId, null, listId, title = "")
        val task = base.copy(title = s.title.trim(), notes = s.notes.ifBlank { null },
            dueDate = if (s.hasDueDate) s.date else null, taskListId = listId)
        val original = originalTask
        val saved = if (original == null) edits.createTask(task) else task.also { edits.updateTask(original, it) }
        // The editor requires a date to set a time (spec 7.4).
        edits.setTaskTime(saved, s.alarmTime.takeIf { s.taskHasTime && s.hasDueDate })
    }

    fun delete() {
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            originalEvent?.let { edits.deleteEvent(it) }
            originalTask?.let { edits.deleteTask(it) }
            close()
        }
    }

    fun retrySync() {
        val id = itemId ?: return
        viewModelScope.launch {
            outbox.retry(accountId, _state.value.type, id)
            sync.request()
            close()
        }
    }

    fun discardChange() {
        val id = itemId ?: return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                outbox.discard(accountId, _state.value.type, id)
                close()
            } catch (_: Exception) {
                _state.update { it.copy(busy = false, message = EditorMessage.OFFLINE) }
            }
        }
    }

    private fun close() = _state.update { it.copy(closed = true, busy = false) }
}
