package com.sincronia.app.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.sincronia.app.ui.theme.GoldDeep
import com.sincronia.app.ui.theme.GoldLight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.sincronia.app.R
import com.sincronia.app.core.alarm.AlarmMode
import com.sincronia.app.core.alarm.OffsetUnit
import com.sincronia.app.core.alarm.ReminderOffset
import com.sincronia.app.data.edit.ItemType
import com.sincronia.app.data.edit.ReadOnlyReason
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ptBr = Locale.forLanguageTag("pt-BR")
private val dateLabel = DateTimeFormatter.ofPattern("EEE, d 'de' MMM 'de' yyyy", ptBr)
private val timeLabel = DateTimeFormatter.ofPattern("HH:mm")

/** Sprint 10 (request of 14/12, option B): rows with an icon each, like Google Agenda; less text on screen. */
private val IconColumn = 56.dp

@Composable
fun EditorScreen(onClose: () -> Unit, viewModel: EditorViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(state.closed) { if (state.closed) onClose() }
    if (state.loading) return
    val editable = state.readOnly == null && !state.busy
    var confirmDelete by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.editor_close))
            }
            Text(stringResource(when {
                state.isNew -> R.string.editor_new
                state.type == ItemType.EVENT -> R.string.editor_event
                else -> R.string.editor_task
            }), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant)
            if (state.readOnly == null) {
                Button(onClick = viewModel::save, enabled = editable) { Text(stringResource(R.string.editor_save)) }
            } else {
                Button(onClick = viewModel::saveAlarmOnly, enabled = !state.busy) { Text(stringResource(R.string.editor_save_alarm)) }
            }
        }
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            if (state.isNew) {
                Row(Modifier.padding(start = IconColumn, end = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(ItemType.EVENT to R.string.editor_type_event, ItemType.TASK to R.string.editor_type_task).forEach { (type, label) ->
                        FilterChip(selected = state.type == type, onClick = { viewModel.edit { it.copy(type = type) } },
                            label = { Text(stringResource(label)) })
                    }
                }
            }
            state.readOnly?.let { reason ->
                Banner(stringResource(when (reason) {
                    ReadOnlyReason.RECURRING -> R.string.editor_read_only_recurring
                    ReadOnlyReason.SPECIAL_TYPE -> R.string.editor_read_only_special
                    ReadOnlyReason.NOT_ORGANIZER -> R.string.editor_read_only_guest
                }))
            }
            if (state.failed) {
                Banner(stringResource(R.string.editor_sync_failed))
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = viewModel::retrySync, enabled = !state.busy) { Text(stringResource(R.string.editor_retry)) }
                    OutlinedButton(onClick = viewModel::discardChange, enabled = !state.busy) {
                        Text(stringResource(R.string.editor_discard))
                    }
                }
            }

            PlainField(state.title, { v -> viewModel.edit { it.copy(title = v) } }, stringResource(R.string.editor_add_title),
                stringResource(R.string.editor_title), editable, Modifier.padding(start = IconColumn - 16.dp),
                MaterialTheme.typography.headlineSmall, singleLine = true)
            HorizontalDivider()

            if (state.type == ItemType.EVENT) {
                SwitchRow(R.drawable.ic_schedule, stringResource(R.string.all_day), null, state.allDay, editable) { v ->
                    viewModel.editTime { it.copy(allDay = v) }
                }
                if (state.allDay) {
                    DateTimeLine(stringResource(R.string.editor_date), state.date, null, editable,
                        onDate = { d -> viewModel.editTime { it.copy(date = d, endDate = if (it.endDate < d) d else it.endDate) } })
                    DateTimeLine(stringResource(R.string.editor_until), state.endDate, null, editable,
                        onDate = { d -> viewModel.editTime { it.copy(endDate = d) } })
                } else {
                    DateTimeLine(stringResource(R.string.editor_start), state.date, state.start, editable,
                        onDate = { d -> viewModel.editTime { it.copy(date = d, endDate = if (it.endDate < d) d else it.endDate) } },
                        onTime = { t -> viewModel.editTime { it.copy(start = t, end = if (it.end == it.start.plusHours(1)) t.plusHours(1) else it.end) } })
                    DateTimeLine(stringResource(R.string.editor_end), state.date, state.end, editable, dateEnabled = false,
                        onDate = {}, onTime = { t -> viewModel.editTime { it.copy(end = t) } })
                }
                HorizontalDivider()
                ImportantRow(state.important, !state.busy) { v -> viewModel.edit { it.copy(important = v) } }
                HorizontalDivider()
                EventAlarmField(state, !state.busy, viewModel)
                RemindersRow(state, editable, viewModel)
                PlainField(state.location, { v -> viewModel.edit { it.copy(location = v) } }, stringResource(R.string.editor_add_location),
                    stringResource(R.string.editor_location), editable, Modifier, MaterialTheme.typography.bodyLarge,
                    singleLine = true, icon = R.drawable.ic_place)
            } else {
                SwitchRow(R.drawable.ic_event, stringResource(R.string.editor_has_date), null, state.hasDueDate, editable) { v ->
                    viewModel.edit { it.copy(hasDueDate = v) }
                }
                if (state.hasDueDate) {
                    DateTimeLine(stringResource(R.string.editor_date), state.date, null, editable,
                        onDate = { d -> viewModel.edit { it.copy(date = d) } })
                    SwitchRow(R.drawable.ic_alarm, stringResource(R.string.editor_task_time), null, state.taskHasTime, editable) { v ->
                        viewModel.edit { it.copy(taskHasTime = v) }
                    }
                    if (state.taskHasTime) {
                        DateTimeLine(stringResource(R.string.editor_alarm_at), null, state.alarmTime, editable,
                            onDate = {}, onTime = { t -> viewModel.edit { it.copy(alarmTime = t) } })
                    }
                }
                HorizontalDivider()
                ListField(state, editable) { id -> viewModel.edit { it.copy(listId = id) } }
            }
            PlainField(state.notes, { v -> viewModel.edit { it.copy(notes = v) } }, stringResource(R.string.editor_add_notes),
                stringResource(R.string.editor_notes), editable, Modifier, MaterialTheme.typography.bodyLarge,
                singleLine = false, icon = R.drawable.ic_notes)
            if (state.accounts.isNotEmpty()) AccountField(state, editable, viewModel::selectAccount)

            when (state.message) {
                EditorMessage.TITLE_REQUIRED -> R.string.editor_title_required
                EditorMessage.END_BEFORE_START -> R.string.editor_end_before_start
                EditorMessage.OFFLINE -> R.string.editor_offline
                EditorMessage.PAST_ALARM -> R.string.editor_past_alarm
                EditorMessage.NONE -> null
            }?.let { Text(stringResource(it), Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = colors.error) }

            if (!state.isNew && state.readOnly == null) {
                HorizontalDivider()
                IconRow(R.drawable.ic_delete, onClick = { confirmDelete = true }, enabled = editable, tint = colors.error) {
                    Text(stringResource(R.string.editor_delete), color = colors.error, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Box(Modifier.height(32.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.editor_delete_confirm)) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; viewModel.delete() }) { Text(stringResource(R.string.editor_delete)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } })
    }
}

@Composable
private fun Banner(text: String) {
    Card(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Text(text, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
    }
}

/** One row of the editor: the icon in its own column on the left, the content beside it. */
@Composable
private fun IconRow(
    icon: Int?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    background: Color = Color.Transparent,
    leading: (@Composable () -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Row(
        modifier.fillMaxWidth().background(background)
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier)
            .padding(end = 16.dp).heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(IconColumn), contentAlignment = Alignment.Center) {
            when {
                leading != null -> leading()
                icon != null -> Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            }
        }
        content()
    }
}

@Composable
private fun SwitchRow(icon: Int, label: String, hint: String?, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    IconRow(icon, Modifier.toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onCheckedChange = null, enabled = enabled)
    }
}

/** Sprint 10: "Dia importante", gold when on; it makes the day's ring in the Agenda calendar stronger. */
@Composable
private fun ImportantRow(important: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    IconRow(R.drawable.ic_star,
        Modifier.toggleable(important, enabled = enabled, role = Role.Switch, onValueChange = onChange),
        tint = if (important) GoldDeep else MaterialTheme.colorScheme.onSurfaceVariant,
        background = if (important) GoldLight.copy(alpha = 0.28f) else Color.Transparent) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.event_important), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.editor_important_hint), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(important, onCheckedChange = null, enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = GoldDeep, checkedThumbColor = Color.White))
    }
}

/** A line with the date on the left and the time on the right, each opening its picker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateTimeLine(
    label: String,
    date: LocalDate?,
    time: LocalTime?,
    enabled: Boolean,
    dateEnabled: Boolean = true,
    onDate: (LocalDate) -> Unit,
    onTime: (LocalTime) -> Unit = {},
) {
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    IconRow(null) {
        if (date != null) {
            Text(date.format(dateLabel).replaceFirstChar { it.titlecase(ptBr) },
                Modifier.weight(1f).clickable(enabled = enabled && dateEnabled) { pickDate = true }.padding(vertical = 12.dp)
                    .semantics { contentDescription = "$label: ${date.format(dateLabel)}" },
                style = MaterialTheme.typography.bodyLarge,
                color = if (dateEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        }
        if (time != null) {
            Text(time.format(timeLabel), Modifier.clickable(enabled = enabled) { pickTime = true }.padding(12.dp)
                .semantics { contentDescription = "$label: ${time.format(timeLabel)}" },
                style = MaterialTheme.typography.titleMedium)
        }
    }
    if (pickDate && date != null) {
        // The picker works in UTC millis; converting through UTC keeps the chosen day.
        val picker = rememberDatePickerState(date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { onDate(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    pickDate = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(picker) }
    }
    if (pickTime && time != null) {
        val picker = rememberTimePickerState(time.hour, time.minute, is24Hour = true)
        AlertDialog(onDismissRequest = { pickTime = false },
            confirmButton = { TextButton(onClick = { onTime(LocalTime.of(picker.hour, picker.minute)); pickTime = false }) { Text(stringResource(R.string.ok)) } },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text(stringResource(R.string.cancel)) } },
            text = { TimePicker(picker) })
    }
}

/** A text field without a box, with a placeholder ("Adicionar local"), like Google Agenda. */
@Composable
private fun PlainField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    label: String,
    enabled: Boolean,
    modifier: Modifier,
    textStyle: androidx.compose.ui.text.TextStyle,
    singleLine: Boolean,
    icon: Int? = null,
) {
    val transparent = Color.Transparent
    val field = @Composable { m: Modifier ->
        TextField(value, onValueChange, m.semantics { contentDescription = label }, enabled = enabled, singleLine = singleLine,
            textStyle = textStyle, placeholder = { Text(placeholder, style = textStyle) },
            colors = TextFieldDefaults.colors(focusedContainerColor = transparent, unfocusedContainerColor = transparent,
                disabledContainerColor = transparent, focusedIndicatorColor = transparent, unfocusedIndicatorColor = transparent,
                disabledIndicatorColor = transparent))
    }
    // The field has 16 dp of padding inside; pulling it back lines its text up with the other rows.
    if (icon == null) field(modifier.fillMaxWidth()) else IconRow(icon) { field(Modifier.weight(1f).offset(x = (-16).dp)) }
}

/** Sprint 10: one row ("Lembretes do Google · padrão"); tapping it opens the details below. */
@Composable
private fun RemindersRow(state: EditorState, enabled: Boolean, viewModel: EditorViewModel) {
    var open by remember { mutableStateOf(false) }
    val summary = if (state.reminderUseDefault) stringResource(R.string.editor_reminders_default_short)
        else pluralStringResource(R.plurals.editor_reminders_count, state.reminders.size, state.reminders.size)
    IconRow(R.drawable.ic_notifications, onClick = { open = !open }) {
        Text(summary, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(if (open) "▴" else "▾", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (open) {
        Column(Modifier.padding(start = IconColumn, end = 16.dp, bottom = 8.dp)) { RemindersField(state, enabled, viewModel) }
    }
}

/** Google reminders of the event: the calendar default or up to 5 own ones, each 0 to 4 weeks before. */
@Composable
private fun RemindersField(state: EditorState, enabled: Boolean, viewModel: EditorViewModel) {
    // null = closed; -1 = adding; otherwise the index being edited.
    var editing by remember { mutableStateOf<Int?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.editor_reminder_default))
                if (state.defaultReminders.isNotEmpty()) {
                    Text(state.defaultReminders.map { offsetLabel(it) }.joinToString(", "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Switch(state.reminderUseDefault, viewModel::setReminderUseDefault, enabled = enabled)
        }
        if (!state.reminderUseDefault) {
            if (state.reminders.isEmpty()) {
                Text(stringResource(R.string.editor_reminder_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            state.reminders.forEachIndexed { index, minutes ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { editing = index }, enabled = enabled, modifier = Modifier.weight(1f)) {
                        Text(offsetLabel(minutes))
                    }
                    TextButton(onClick = { viewModel.removeReminder(index) }, enabled = enabled) {
                        Text(stringResource(R.string.editor_reminder_remove))
                    }
                }
            }
            val full = state.reminders.size >= ReminderOffset.MAX_REMINDERS
            TextButton(onClick = { editing = -1 }, enabled = enabled && !full) {
                Text(stringResource(R.string.editor_reminder_add))
            }
            if (full) {
                Text(stringResource(R.string.editor_reminder_max),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    editing?.let { index ->
        val others = state.reminders.filterIndexed { i, _ -> i != index }
        OffsetDialog(initial = state.reminders.getOrNull(index) ?: 60, taken = others,
            onDismiss = { editing = null },
            onConfirm = { minutes -> viewModel.putReminder(index.takeIf { it >= 0 }, minutes); editing = null })
    }
}

/** "Quanto tempo antes": amount + unit, 0 to 4 weeks (Google's limit), with the limit explained. */
@Composable
private fun OffsetDialog(initial: Int, taken: List<Int> = emptyList(), onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val start = remember(initial) { ReminderOffset.split(initial) }
    var amount by remember { mutableStateOf(start.amount.toString()) }
    var unit by remember { mutableStateOf(start.unit) }
    val minutes = ReminderOffset.parse(amount, unit)
    val repeated = minutes != null && minutes in taken
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.editor_offset_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(amount, { v -> amount = v.filter(Char::isDigit).take(6) }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.editor_offset_amount)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = minutes == null || repeated)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    OffsetUnit.entries.forEachIndexed { index, option ->
                        SegmentedButton(selected = unit == option, onClick = { unit = option },
                            shape = SegmentedButtonDefaults.itemShape(index, OffsetUnit.entries.size)) {
                            Text(stringResource(unitLabel(option)), maxLines = 1)
                        }
                    }
                }
                Text(stringResource(when {
                    repeated -> R.string.editor_offset_repeated
                    minutes == null && amount.isNotBlank() -> R.string.editor_offset_too_long
                    else -> R.string.editor_offset_limit
                }), style = MaterialTheme.typography.bodySmall,
                    color = if (minutes == null || repeated) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = { minutes?.let(onConfirm) }, enabled = minutes != null && !repeated) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } })
}

private fun unitLabel(unit: OffsetUnit): Int = when (unit) {
    OffsetUnit.MINUTES -> R.string.unit_minutes
    OffsetUnit.HOURS -> R.string.unit_hours
    OffsetUnit.DAYS -> R.string.unit_days
    OffsetUnit.WEEKS -> R.string.unit_weeks
}

/** 1440 -> "1 dia antes", 120 -> "2 h antes", 0 -> "Na hora do início". */
@Composable
private fun offsetLabel(minutes: Int): String {
    val offset = ReminderOffset.split(minutes)
    if (offset.amount == 0) return stringResource(R.string.editor_alarm_at_start)
    return when (offset.unit) {
        OffsetUnit.MINUTES -> stringResource(R.string.editor_reminder_minutes, offset.amount)
        OffsetUnit.HOURS -> stringResource(R.string.editor_reminder_hours, offset.amount)
        OffsetUnit.DAYS -> pluralStringResource(R.plurals.editor_reminder_days, offset.amount, offset.amount)
        OffsetUnit.WEEKS -> pluralStringResource(R.plurals.editor_reminder_weeks, offset.amount, offset.amount)
    }
}

/** Local alarm of an event; editable even when the event itself is read-only. */
@Composable
private fun EventAlarmField(state: EditorState, enabled: Boolean, viewModel: EditorViewModel) {
    var open by remember { mutableStateOf(false) }
    var custom by remember { mutableStateOf(false) }
    val options: List<Pair<String, Int?>> = if (state.allDay) {
        listOf(AlarmMode.OFF to null, AlarmMode.TIME to null)
    } else {
        val presets = listOf(0, 5, 10, 15, 30, 60)
        val own = state.alarmOffset.takeIf { state.alarmMode == AlarmMode.OFFSET && it !in presets }
        listOf(AlarmMode.AUTO to null, AlarmMode.OFF to null) +
            (presets + listOfNotNull(own)).sorted().map { AlarmMode.OFFSET to it }
    }
    val current = if (state.allDay && state.alarmMode != AlarmMode.TIME) AlarmMode.OFF else state.alarmMode
    Box {
        IconRow(R.drawable.ic_alarm, onClick = { open = true }, enabled = enabled) {
            Text("${stringResource(R.string.editor_alarm)} · ${alarmLabel(current, state.alarmOffset)}", Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge)
        }
        DropdownMenu(open, { open = false }) {
            options.forEach { (mode, minutes) ->
                DropdownMenuItem(text = { Text(alarmLabel(mode, minutes ?: state.alarmOffset)) }, onClick = {
                    viewModel.edit { it.copy(alarmMode = mode, alarmOffset = minutes ?: it.alarmOffset) }
                    open = false
                })
            }
            if (!state.allDay) {
                DropdownMenuItem(text = { Text(stringResource(R.string.editor_alarm_custom)) }, onClick = {
                    open = false
                    custom = true
                })
            }
        }
    }
    if (custom) {
        OffsetDialog(initial = state.alarmOffset, onDismiss = { custom = false }, onConfirm = { minutes ->
            viewModel.edit { it.copy(alarmMode = AlarmMode.OFFSET, alarmOffset = minutes) }
            custom = false
        })
    }
    if (current == AlarmMode.TIME) {
        DateTimeLine(stringResource(R.string.editor_alarm_at), null, state.alarmTime, enabled,
            onDate = {}, onTime = { t -> viewModel.edit { it.copy(alarmTime = t) } })
    }
    if (state.seriesId != null) {
        IconRow(null, Modifier.toggleable(state.seriesOff, enabled = enabled, role = Role.Switch) { v -> viewModel.edit { it.copy(seriesOff = v) } }) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.editor_series_off))
                Text(stringResource(R.string.editor_series_off_hint), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(state.seriesOff, onCheckedChange = null, enabled = enabled)
        }
    }
}

@Composable
private fun alarmLabel(mode: String, minutes: Int): String = when (mode) {
    AlarmMode.AUTO -> stringResource(R.string.editor_alarm_auto)
    AlarmMode.OFF -> stringResource(R.string.editor_alarm_off)
    AlarmMode.TIME -> stringResource(R.string.editor_alarm_time)
    else -> offsetLabel(minutes)
}

@Composable
private fun ListField(state: EditorState, enabled: Boolean, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val current = state.lists.firstOrNull { it.googleId == state.listId }?.title.orEmpty()
    Box {
        IconRow(R.drawable.ic_list, onClick = { open = true }, enabled = enabled && state.lists.size > 1) {
            Text("${stringResource(R.string.editor_list)} · $current", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        }
        DropdownMenu(open, { open = false }) {
            state.lists.forEach { list ->
                DropdownMenuItem(text = { Text(list.title) }, onClick = { onPick(list.googleId); open = false })
            }
        }
    }
}

/** Sprint 2: which account a new item goes to, with the color of each account. */
@Composable
private fun AccountField(state: EditorState, enabled: Boolean, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val current = state.accounts.firstOrNull { it.accountId == state.accountId } ?: state.accounts.first()
    Box {
        IconRow(null, onClick = { open = true }, enabled = enabled, leading = { AccountDot(current.color) }) {
            Text("${stringResource(R.string.editor_account)} · ${current.label}", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        }
        DropdownMenu(open, { open = false }) {
            state.accounts.forEach { option ->
                DropdownMenuItem(text = { Text(option.label) }, leadingIcon = { AccountDot(option.color) },
                    onClick = { onPick(option.accountId); open = false })
            }
        }
    }
}

@Composable
private fun AccountDot(argb: Long) {
    Box(Modifier.size(14.dp).clip(CircleShape).background(Color(argb)))
}
