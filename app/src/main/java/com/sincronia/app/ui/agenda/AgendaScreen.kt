package com.sincronia.app.ui.agenda

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.sincronia.app.R
import com.sincronia.app.ui.components.LocalAccountColors
import com.sincronia.app.core.database.EventEntity
import com.sincronia.app.ui.components.EventCard
import com.sincronia.app.ui.components.ItemActions
import com.sincronia.app.ui.components.NewItemButton
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import com.sincronia.app.ui.components.TaskCard
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneOffset
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

@Composable
fun AgendaScreen(actions: ItemActions, viewModel: AgendaViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsState()
    val accountColors = state.colors
    CompositionLocalProvider(LocalAccountColors provides accountColors) {
    val first = state.selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val format = remember { DateTimeFormatter.ofPattern("EEE", Locale.forLanguageTag("pt-BR")) }
    var drag = 0f
    var picking by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().pointerInput(Unit) {
        detectHorizontalDragGestures(onDragEnd = {
            if (drag > 80) viewModel.moveWeek(-1)
            if (drag < -80) viewModel.moveWeek(1)
            drag = 0f
        }) { change, amount -> change.consume(); drag += amount }
    }) {
        Text(stringResource(R.string.nav_agenda), modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.headlineMedium)
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            val previousLabel = stringResource(R.string.agenda_previous_week)
            val nextLabel = stringResource(R.string.agenda_next_week)
            OutlinedButton(onClick = { viewModel.moveWeek(-1) },
                modifier = Modifier.semantics { contentDescription = previousLabel }) {
                Text(stringResource(R.string.previous_arrow))
            }
            val pickLabel = stringResource(R.string.agenda_pick_day)
            TextButton(onClick = { picking = true }, modifier = Modifier.semantics { contentDescription = pickLabel }) {
                Text("${first.dayOfMonth}/${first.monthValue} – ${first.plusDays(6).dayOfMonth}/${first.plusDays(6).monthValue} ▾",
                    style = MaterialTheme.typography.titleMedium)
            }
            OutlinedButton(onClick = { viewModel.moveWeek(1) },
                modifier = Modifier.semantics { contentDescription = nextLabel }) {
                Text(stringResource(R.string.next_arrow))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            (0L..6L).forEach { offset ->
                val day = first.plusDays(offset)
                // Sprint 2: one dot per account with something that day, in the account's color.
                val dayAccounts = (state.weekEvents.filter { it.covers(day) }.map { it.accountId } +
                    state.weekTasks.filter { it.dueDate == day }.map { it.accountId }).toSet()
                val dotColors = state.colors.filterKeys { it in dayAccounts }.values.toList()
                val selected = day == state.selected
                Card(
                    modifier = Modifier.weight(1f).padding(2.dp).clickable { viewModel.select(day) },
                    border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                ) {
                    Text(format.format(day), Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                    Text(day.dayOfMonth.toString(), Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                    Row(Modifier.fillMaxWidth().height(20.dp), horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically) {
                        dotColors.forEach { argb ->
                            Box(Modifier.padding(horizontal = 1.dp).size(6.dp).clip(CircleShape).background(Color(argb)))
                        }
                    }
                }
            }
        }
        Text(state.selected.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", Locale.forLanguageTag("pt-BR"))),
            modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium)
        if (state.loading) Text(stringResource(R.string.loading), Modifier.padding(16.dp))
        else if (state.events.isEmpty() && state.tasks.isEmpty()) Text(stringResource(R.string.agenda_empty), Modifier.padding(16.dp))
        else LazyColumn(Modifier.fillMaxSize()) {
            items(state.events, key = { it.localId }) { event ->
                EventCard(event, state.selected, onClick = { actions.openEvent(event.localId) })
            }
            items(state.tasks, key = { it.localId }) { task ->
                TaskCard(task, stringResource(R.string.task_no_time), onClick = { actions.openTask(task.localId) },
                    onCompletedChange = { viewModel.setCompleted(task, it) })
            }
        }
    }
    NewItemButton({ actions.newItem(state.selected, null, null) }, Modifier.align(Alignment.BottomEnd))
    }
    if (picking) MonthPicker(state.selected, onDismiss = { picking = false }) { day ->
        viewModel.select(day)
        picking = false
    }
    }
}

/** Month calendar to jump to any day; the strip then shows that day's week with it selected. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MonthPicker(selected: LocalDate, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    // The picker works in UTC millis; converting through UTC keeps the chosen day.
    val picker = rememberDatePickerState(selected.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
    DatePickerDialog(onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                picker.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    ?: onDismiss()
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) { DatePicker(picker) }
}

private fun EventEntity.covers(date: LocalDate): Boolean = if (allDay) {
    startDate != null && endDate != null && startDate <= date && endDate > date
} else {
    val start = date.atStartOfDay(ZoneId.systemDefault()).toInstant()
    val end = date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant()
    startAt != null && endAt != null && startAt < end && endAt > start
}
