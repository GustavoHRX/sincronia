package com.sincronia.app.ui.agenda

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.sincronia.app.R
import com.sincronia.app.ui.components.AnimatedItem
import com.sincronia.app.ui.components.EventCard
import com.sincronia.app.ui.components.ItemActions
import com.sincronia.app.ui.components.LocalAccountColors
import com.sincronia.app.ui.components.NewItemButton
import com.sincronia.app.ui.components.TaskCard
import com.sincronia.app.ui.components.goldRing
import com.sincronia.app.ui.components.isLightTheme
import com.sincronia.app.ui.components.rememberGoldShine
import com.sincronia.app.ui.components.slideSideways
import com.sincronia.app.ui.habits.HabitProgress
import com.sincronia.app.ui.theme.GoldDeep
import com.sincronia.app.ui.theme.GoldLight
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ptBr = Locale.forLanguageTag("pt-BR")
private val monthFormat = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", ptBr)
private val dayTitleFormat = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", ptBr)
private val shortDayFormat = DateTimeFormatter.ofPattern("EEE, d 'de' MMM", ptBr)
private val cellDateFormat = DateTimeFormatter.ofPattern("d 'de' MMMM", ptBr)

/** Text on the gold banner: dark brown, readable on both ends of the gradient. */
private val OnGoldBanner = Color(0xFF4A3300)

/**
 * Sprint 10 (request of 14/12, option A): the Agenda is a month calendar in blocks, like Hábitos. A day
 * with important events gets the gold ring, stronger for each one (up to 3), and the selected day's
 * important events show in a gold banner on top. The items of the selected day come below the calendar.
 */
@Composable
fun AgendaScreen(actions: ItemActions, viewModel: AgendaViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsState()
    var picking by remember { mutableStateOf(false) }
    CompositionLocalProvider(LocalAccountColors provides state.colors) {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                // A sideways drag outside the calendar is absorbed, so it does not open the item under the finger.
                Modifier.fillMaxSize().pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> change.consume() } },
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                // The banner shares the item of the month header, so it never ends up scrolled above the top.
                item(key = "month") {
                    Column {
                        val important = state.importantOn(state.selected)
                        androidx.compose.animation.AnimatedVisibility(important.isNotEmpty()) {
                            ImportantBanner(state.selected, state.today, important.map { it.title })
                        }
                        MonthHeader(state, onPrevious = { viewModel.moveMonth(-1) }, onNext = { viewModel.moveMonth(1) },
                            onPick = { picking = true })
                    }
                }
                item(key = "grid") { MonthCalendar(state, viewModel::select, viewModel::moveMonth) }
                item(key = "day") {
                    val title = if (state.selected == state.today) stringResource(R.string.agenda_today_title)
                        else state.selected.format(dayTitleFormat).replaceFirstChar { it.titlecase(ptBr) }
                    Text(title, Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 4.dp).semantics { heading() },
                        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
                when {
                    state.loading -> item(key = "loading") { Text(stringResource(R.string.loading), Modifier.padding(16.dp)) }
                    state.events.isEmpty() && state.tasks.isEmpty() -> item(key = "empty") {
                        Text(stringResource(R.string.agenda_empty), Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    else -> {
                        items(state.events, key = { "e-${it.accountId}-${it.localId}" }) { event ->
                            AnimatedItem {
                                EventCard(event, state.selected, important = state.isImportant(event),
                                    onClick = { actions.openEvent(event.localId) })
                            }
                        }
                        items(state.tasks, key = { "t-${it.accountId}-${it.localId}" }) { task ->
                            AnimatedItem {
                                TaskCard(task, stringResource(R.string.task_no_time), onClick = { actions.openTask(task.localId) },
                                    onCompletedChange = { viewModel.setCompleted(task, it) })
                            }
                        }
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

/** Sprint 10: "Hoje é um dia importante" (or the date), with the titles of the day's important events. */
@Composable
private fun ImportantBanner(day: LocalDate, today: LocalDate, titles: List<String>) {
    val title = if (day == today) stringResource(R.string.agenda_important_today)
        else stringResource(R.string.agenda_important_day, day.format(shortDayFormat).replaceFirstChar { it.titlecase(ptBr) })
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.horizontalGradient(listOf(GoldDeep, GoldLight)))
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(painterResource(R.drawable.ic_star), contentDescription = null, tint = OnGoldBanner, modifier = Modifier.size(28.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = OnGoldBanner)
            Text(titles.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = OnGoldBanner,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MonthHeader(state: AgendaUiState, onPrevious: () -> Unit, onNext: () -> Unit, onPick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious) {
            Icon(painterResource(R.drawable.ic_chevron_left), contentDescription = stringResource(R.string.agenda_previous_month))
        }
        AnimatedContent(targetState = state.month, transitionSpec = { slideSideways(forward = targetState > initialState) },
            modifier = Modifier.weight(1f), label = "agendaMonthTitle") { month ->
            val pickLabel = stringResource(R.string.agenda_pick_day)
            Text(month.atDay(1).format(monthFormat).replaceFirstChar { it.titlecase(ptBr) },
                Modifier.fillMaxWidth().clickable(onClick = onPick).padding(vertical = 8.dp)
                    .semantics { heading(); contentDescription = pickLabel },
                style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        }
        IconButton(onClick = onNext) {
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = stringResource(R.string.agenda_next_month))
        }
    }
}

/** The month in blocks, weekdays on top (Sunday first, as in Hábitos); dragging it sideways changes the month. */
@Composable
private fun MonthCalendar(state: AgendaUiState, onSelect: (LocalDate) -> Unit, onMoveMonth: (Long) -> Unit) {
    val shine = rememberGoldShine()
    var drag = 0f
    AnimatedContent(
        targetState = state,
        contentKey = { it.month },
        transitionSpec = { slideSideways(forward = targetState.month > initialState.month) },
        modifier = Modifier.pointerInput(Unit) {
            detectHorizontalDragGestures(onDragEnd = {
                if (drag > 80) onMoveMonth(-1)
                if (drag < -80) onMoveMonth(1)
                drag = 0f
            }) { change, amount -> change.consume(); drag += amount }
        },
        label = "agendaMonth",
    ) { shown ->
        val weeks = remember(shown.month) { HabitProgress.monthColumns(shown.month) }
        val taskDays = shown.taskDays
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                stringArrayResource(R.array.habits_weekdays).forEach { label ->
                    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
            weeks.forEach { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    week.forEach { day ->
                        Box(Modifier.weight(1f).aspectRatio(1f)) {
                            if (day != null) {
                                val accounts = AgendaMonth.accountsOn(day, shown.monthEvents, taskDays)
                                DayBlock(day, shown, shown.level(day), shown.colors.filterKeys { it in accounts }.values.toList(),
                                    shine, onSelect)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayBlock(
    day: LocalDate,
    state: AgendaUiState,
    level: Int,
    dots: List<Long>,
    shine: () -> Float,
    onSelect: (LocalDate) -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    val colors = MaterialTheme.colorScheme
    val lightTheme = isLightTheme()
    val past = day.isBefore(state.today)
    val isToday = day == state.today
    val isSelected = day == state.selected
    val date = day.format(cellDateFormat)
    val description = if (level > 0) pluralStringResource(R.plurals.agenda_cell_important, level, date, level) else date
    Box(
        Modifier
            .fillMaxSize()
            // Sprint 10: the halo behind the ring grows with the level (2 and 3 important events).
            .then(if (level >= 2) Modifier.drawBehind {
                val spread = (level - 1) * 2.5.dp.toPx()
                drawRoundRect(GoldDeep.copy(alpha = 0.10f * level), cornerRadius = androidx.compose.ui.geometry.CornerRadius(14.dp.toPx()),
                    topLeft = androidx.compose.ui.geometry.Offset(-spread, -spread),
                    size = androidx.compose.ui.geometry.Size(size.width + spread * 2, size.height + spread * 2),
                    style = Stroke(spread))
            } else Modifier)
            .then(if (level > 0) Modifier.goldRing(shape, ringWidth(level), lightTheme, shine) else Modifier)
            .clip(shape)
            .background(if (past) colors.primaryContainer.copy(alpha = 0.55f) else colors.primaryContainer.copy(alpha = 0.28f))
            .then(when {
                isSelected -> Modifier.border(2.dp, colors.onSurface, shape)
                isToday -> Modifier.border(2.dp, colors.primary, shape)
                else -> Modifier
            })
            .clickable(role = Role.Button) { onSelect(day) }
            .semantics { contentDescription = description; selected = isSelected },
    ) {
        Text(day.dayOfMonth.toString(), Modifier.align(Alignment.Center),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (level > 0 || isToday) FontWeight.Bold else FontWeight.Medium,
            color = if (isToday) colors.primary else colors.onSurface)
        if (level > 0) {
            Text("★".repeat(level), Modifier.align(Alignment.TopEnd).padding(top = 1.dp, end = 3.dp),
                style = MaterialTheme.typography.labelSmall, color = if (lightTheme) Color(0xFFB8860B) else GoldLight)
        }
        if (dots.isNotEmpty()) {
            Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                dots.take(3).forEach { argb -> Box(Modifier.size(5.dp).clip(CircleShape).background(Color(argb))) }
            }
        }
    }
}

/** 1 important event: thin ring; 2: thicker; 3: the thickest (the halo grows too). */
private fun ringWidth(level: Int) = when (level) {
    1 -> 1.5.dp
    2 -> 2.5.dp
    else -> 3.5.dp
}

/** Month calendar to jump to any day. */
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
