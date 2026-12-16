package com.sincronia.app.ui.habits

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.hilt.navigation.compose.hiltViewModel
import com.sincronia.app.R
import com.sincronia.app.core.database.GoalEntity
import com.sincronia.app.core.database.HabitEntity
import com.sincronia.app.ui.components.goldRing
import com.sincronia.app.ui.components.isLightTheme
import com.sincronia.app.ui.components.rememberGoldShine
import com.sincronia.app.ui.goals.GoalProgress
import com.sincronia.app.ui.levels.LocalSkin
import com.sincronia.app.ui.components.streakLink
import com.sincronia.app.ui.goals.ProgressBar
import androidx.compose.ui.graphics.SolidColor
import com.sincronia.app.data.settings.AppMode
import com.sincronia.app.ui.components.AnimatedItem
import com.sincronia.app.ui.components.slideSideways
import com.sincronia.app.ui.shell.accent
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val ptBr = Locale.forLanguageTag("pt-BR")
private val monthFormat = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", ptBr)
private val dayFormat = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", ptBr)
private val cellDateFormat = DateTimeFormatter.ofPattern("d 'de' MMMM", ptBr)

/** How long the green takes to rise in a day square. */
private const val FILL_MS = 350

/** Largest day square: phones fill the width below this; tablets and landscape stop here. */
private val MAX_CELL = 72.dp

/**
 * Sprint 4: habits of the month in a GitHub-style grid. Sprint 11: each day takes one of five shades, from
 * gray (no habit done) to dark green (all done). Under the grid, the habits of the
 * selected day are marked.
 */
@Composable
fun HabitsScreen(onOpenGoals: () -> Unit, onNewGoal: (Long) -> Unit, viewModel: HabitsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsState()
    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<HabitEntity?>(null) }
    var deleting by remember { mutableStateOf<HabitEntity?>(null) }
    var attaching by remember { mutableStateOf<HabitEntity?>(null) }
    var yesterday by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 96.dp)) {
            item(key = "month") { MonthHeader(state, viewModel::previousMonth, viewModel::nextMonth, onOpenGoals) }
            item(key = "grid") {
                MonthGrid(state) { day ->
                    viewModel.select(day)
                    // Sprint 7: yesterday can still be changed, and asks about the habits left open.
                    if (HabitLock.isYesterday(day, state.today) && state.habits.isNotEmpty()) yesterday = true
                }
            }
            if (state.loaded && state.habits.isNotEmpty()) item(key = "summary") { SummaryCards(state) }
            if (state.loaded && state.habits.isEmpty()) {
                item(key = "empty") { AnimatedItem { EmptyHabits(onAdd = { adding = true }) } }
            } else if (state.loaded) {
                item(key = "day") { AnimatedItem { DayTitle(state) } }
                val ofDay = state.habitsOfSelectedDay
                if (HabitLock.isLocked(state.selected, state.today) && ofDay.isNotEmpty()) {
                    item(key = "locked") { AnimatedItem {
                        Text(stringResource(R.string.habits_locked), Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } }
                }
                if (ofDay.isEmpty()) {
                    item(key = "none") { AnimatedItem {
                        Text(stringResource(R.string.habits_none_on_day), Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } }
                }
                items(ofDay, key = { "habit-${it.id}" }) { habit ->
                    AnimatedItem {
                        HabitRow(habit, state.isDone(habit), enabled = state.canEditSelected, inGoal = state.inGoal(habit),
                            onDoneChange = {
                                if (HabitLock.isYesterday(state.selected, state.today)) yesterday = true else viewModel.setDone(habit, it)
                            },
                            onRename = { renaming = habit }, onDelete = { deleting = habit }, onAttach = { attaching = habit })
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { adding = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = AppMode.HABITS.accent(),
            contentColor = onGreen(AppMode.HABITS.accent()),
        ) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.habits_add))
        }
    }

    if (adding) {
        // Sprint 10 (request of 14/12, option A): a sheet with suggestions and a preview of the grid.
        NewHabitSheet(activeToday = HabitProgress.activeOn(state.today, state.habits).size, onDismiss = { adding = false }) { name, attach ->
            viewModel.add(name) { created -> if (attach) attaching = created }
            adding = false
        }
    }
    renaming?.let { habit ->
        NameDialog(title = stringResource(R.string.habits_rename), initial = habit.name, onDismiss = { renaming = null }) {
            viewModel.rename(habit, it)
            renaming = null
        }
    }
    if (yesterday) {
        YesterdayDialog(state, onDismiss = { yesterday = false }) { done ->
            viewModel.saveDay(state.today.minusDays(1), done)
            yesterday = false
        }
    }
    attaching?.let { habit ->
        AttachDialog(habit, state.goals.goals.filter { !it.archived }, attachedTo = state.goals.goalsOf(habit.id).map { it.id }.toSet(),
            onDismiss = { attaching = null },
            onChange = { goal, attached -> viewModel.setAttached(habit, goal, attached) },
            onNewGoal = { attaching = null; onNewGoal(habit.id) })
    }
    deleting?.let { habit ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.habits_delete_title, habit.name)) },
            text = { Text(stringResource(R.string.habits_delete_text)) },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(habit); deleting = null }) { Text(stringResource(R.string.habits_delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun MonthHeader(state: HabitsUiState, onPrevious: () -> Unit, onNext: () -> Unit, onOpenGoals: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevious) {
                Icon(painterResource(R.drawable.ic_chevron_left), contentDescription = stringResource(R.string.habits_month_prev))
            }
            AnimatedContent(
                targetState = state.month,
                transitionSpec = { slideSideways(forward = targetState > initialState) },
                modifier = Modifier.weight(1f),
                label = "monthTitle",
            ) { month ->
                Text(month.atDay(1).format(monthFormat).replaceFirstChar { it.titlecase(ptBr) },
                    Modifier.fillMaxWidth().semantics { heading() }, style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center)
            }
            IconButton(onClick = onNext, enabled = state.canGoForward) {
                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = stringResource(R.string.habits_month_next))
            }
        }
        // Sprint 8: the current streak, in days with at least one habit done.
        if (state.streak > 0) {
            Text(pluralStringResource(R.plurals.habits_streak, state.streak, state.streak), Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelLarge, color = AppMode.GOALS.accent(), textAlign = TextAlign.Center)
        }
        MonthGoals(state, onOpenGoals)
    }
}

/**
 * Sprint 7 (answer 4 of the plan): "Metas deste mês" instead of the Sprint 6 bar. One line per goal of the
 * month: name, a thin bar, the count and the percentage beside it ("Treinar 7/12 · 58%"); with several
 * habits, a smaller line for each. Green here, because this is the Hábitos tab (each tab keeps its color).
 */
@Composable
private fun MonthGoals(state: HabitsUiState, onOpenGoals: () -> Unit) {
    val goals = state.monthGoals
    if (goals.isEmpty()) return
    val green = AppMode.HABITS.accent()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.habits_goals_title), Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleSmall, color = green)
            TextButton(onClick = onOpenGoals) { Text(stringResource(R.string.habits_goals_all), color = green) }
        }
        goals.forEach { (goal, progress) ->
            Column(Modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(goal.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(stringResource(R.string.goals_count, progress.done, progress.target, progress.percent),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (progress.status == GoalProgress.Status.MET) green else MaterialTheme.colorScheme.onSurface)
                }
                ProgressBar(progress.done.toFloat() / progress.target.coerceAtLeast(1), SolidColor(green), height = 6.dp)
                if (progress.habits.size > 1) {
                    progress.habits.forEach { count ->
                        Text(stringResource(R.string.goals_habit_count, state.goals.habitName(count.habitId),
                            count.done.coerceAtMost(count.target), count.target) + if (count.reached) "  ✓" else "",
                            style = MaterialTheme.typography.bodySmall, color = muted)
                    }
                }
            }
        }
    }
}

/** Sprint 7: the habits of yesterday, which can still be changed (the day closes tomorrow). */
@Composable
private fun YesterdayDialog(state: HabitsUiState, onDismiss: () -> Unit, onSave: (Set<Long>) -> Unit) {
    val day = state.today.minusDays(1)
    val habits = HabitProgress.activeOn(day, state.habits)
    var done by remember { mutableStateOf(habits.filter { state.isDone(it, day) }.map { it.id }.toSet()) }
    val green = AppMode.HABITS.accent()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.habits_yesterday_title)) },
        text = {
            Column {
                Text(stringResource(R.string.habits_yesterday_text), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                habits.forEach { habit ->
                    val checked = habit.id in done
                    Row(Modifier.fillMaxWidth().clickable(role = Role.Checkbox) { done = if (checked) done - habit.id else done + habit.id },
                        verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(10.dp),
                            colors = CheckboxDefaults.colors(checkedColor = green))
                        Text(habit.name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(done) }) { Text(stringResource(R.string.habits_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Sprint 7: "Anexar a uma meta…" from the habit menu (the other place to attach is the goal editor). */
@Composable
private fun AttachDialog(
    habit: HabitEntity,
    goals: List<GoalEntity>,
    attachedTo: Set<Long>,
    onDismiss: () -> Unit,
    onChange: (GoalEntity, Boolean) -> Unit,
    onNewGoal: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.habits_attach_title, habit.name)) },
        text = {
            Column {
                if (goals.isEmpty()) {
                    Text(stringResource(R.string.habits_attach_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                goals.forEach { goal ->
                    val checked = goal.id in attachedTo
                    Row(Modifier.fillMaxWidth().clickable(role = Role.Checkbox) { onChange(goal, !checked) },
                        verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(10.dp),
                            colors = CheckboxDefaults.colors(checkedColor = AppMode.HABITS.accent()))
                        Text(goal.title, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                TextButton(onClick = onNewGoal) { Text(stringResource(R.string.habits_attach_new), color = AppMode.HABITS.accent()) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
    )
}

/**
 * Sprint 5: changing the month slides the grid sideways; each month keeps its own data while it
 * leaves, and the height follows the number of weeks.
 */
@Composable
private fun MonthGrid(state: HabitsUiState, onSelect: (LocalDate) -> Unit) {
    // Sprint 7: one shine for every gold ring of the grid.
    val shine = rememberGoldShine()
    AnimatedContent(
        targetState = state,
        contentKey = { it.month },
        transitionSpec = { slideSideways(forward = targetState.month > initialState.month) },
        label = "monthGrid",
    ) { shown -> MonthGridContent(shown, shine, onSelect) }
}

@Composable
private fun MonthGridContent(state: HabitsUiState, shine: () -> Float, onSelect: (LocalDate) -> Unit) {
    // Sprint 10 (request of 14/12): weekdays on top and one row per week, as most calendars do.
    val weeks = remember(state.month) { HabitProgress.monthColumns(state.month) }
    val weekdays = stringArrayResource(R.array.habits_weekdays)
    val gap = 6.dp
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        // The squares share the whole width, all the same size; the cap only matters on tablets and in landscape.
        val cell = min(MAX_CELL, (maxWidth - gap * 6) / 7)
        Column(Modifier.align(Alignment.Center), verticalArrangement = Arrangement.spacedBy(gap)) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                weekdays.forEach { label ->
                    Box(Modifier.width(cell), contentAlignment = Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            weeks.forEach { week ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    week.forEach { day ->
                        if (day == null) Box(Modifier.size(cell)) else DayCell(day, state, cell, shine, onSelect)
                    }
                }
            }
            ShadeLegend(Modifier.align(Alignment.End).padding(top = 4.dp))
        }
    }
}

/**
 * Sprint 11: the shades of the calendar, from "no habit done" to "every habit done". On a light background the
 * last one is the darkest green; on a dark background, the brightest (as on GitHub).
 */
@Composable
private fun habitShades(): List<Color> {
    val green = AppMode.HABITS.accent()
    val colors = MaterialTheme.colorScheme
    val darkTheme = colors.background.luminance() < 0.5f
    val empty = if (darkTheme) colors.surfaceContainerHighest else colors.surfaceDim
    val full = if (darkTheme) lerp(green, Color.White, 0.3f) else lerp(green, Color.Black, 0.3f)
    return listOf(empty, lerp(empty, green, 0.38f), lerp(empty, green, 0.68f), green, full)
}

/** Sprint 11: "Menos ▢▢▢▢▢ Mais" under the calendar; the last square has the gold ring of the perfect day. */
@Composable
private fun ShadeLegend(modifier: Modifier = Modifier) {
    val shades = habitShades()
    val lightTheme = isLightTheme()
    val shape = RoundedCornerShape(3.dp)
    val label = stringResource(R.string.habits_legend)
    Row(modifier.semantics(mergeDescendants = true) { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.habits_legend_less), style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        shades.forEachIndexed { index, color ->
            Box(Modifier.size(12.dp)
                .then(if (index == shades.lastIndex) Modifier.goldRing(shape, 1.5.dp, lightTheme, { 0.5f }, { 0f }, LocalSkin.current.style.ringColors) else Modifier)
                .clip(shape).background(color))
        }
        Text(stringResource(R.string.habits_legend_more), style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Sprint 10: média do mês, dias perfeitos and today's score, in three cards under the calendar. */
@Composable
private fun SummaryCards(state: HabitsUiState) {
    val green = AppMode.HABITS.accent()
    val average = HabitProgress.monthAverage(state.month, state.today, state.habits, state.checks)
    val perfect = HabitProgress.perfectDays(state.month, state.today, state.habits, state.checks)
    val active = HabitProgress.activeOn(state.today, state.habits)
    val doneToday = active.count { state.isDone(it, state.today) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SummaryCard(average?.let { "${(it * 100).roundToInt()}%" } ?: "—", stringResource(R.string.habits_card_average), green, Modifier.weight(1f))
        SummaryCard(perfect.toString(), stringResource(R.string.habits_card_perfect), AppMode.GOALS.accent(), Modifier.weight(1f))
        SummaryCard("$doneToday/${active.size}", stringResource(R.string.habits_card_today), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
    }
}

@Composable
private fun SummaryCard(value: String, label: String, color: Color, modifier: Modifier) {
    androidx.compose.material3.Card(modifier.semantics(mergeDescendants = true) {},
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = color)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DayCell(day: LocalDate, state: HabitsUiState, size: Dp, shine: () -> Float, onSelect: (LocalDate) -> Unit) {
    val future = day.isAfter(state.today)
    val fraction = if (future) null else HabitProgress.fraction(day, state.habits, state.checks)
    val green = AppMode.HABITS.accent()
    // Sprint 11 (option A of 14/12): the whole square takes a shade, from gray to dark green, by how many
    // habits were done. Marking one changes the shade smoothly.
    val shades = habitShades()
    val level = if (future) 0 else HabitProgress.level(fraction)
    val shade by animateColorAsState(shades[level], tween(FILL_MS), label = "dayShade")
    // Sprint 5: when the last habit of the day is marked, the square gives a small jump after the green
    // reaches the top. Only on the change: opening the screen or the month does not make full days jump.
    val full = fraction != null && fraction >= 1f
    val pop = remember { Animatable(1f) }
    // Sprint 7: the gold ring of the perfect day shines stronger once, right after the jump.
    val boost = remember { Animatable(0f) }
    val wasFull = remember { booleanArrayOf(full) }
    LaunchedEffect(full) {
        if (full && !wasFull[0]) {
            delay(FILL_MS - 100L)
            pop.animateTo(1.12f, tween(120))
            pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
            boost.animateTo(1f, tween(250))
            boost.animateTo(0f, tween(900))
        }
        wasFull[0] = full
    }
    val isSelected = day == state.selected
    val isToday = day == state.today
    // Sprint 8: the shape of the day comes from the theme (leaves in Natureza).
    val skin = LocalSkin.current.style
    val shape = skin.dayShape
    val active = HabitProgress.activeOn(day, state.habits).size
    val done = (fraction ?: 0f) * active
    val date = day.format(cellDateFormat)
    val description = when {
        future -> stringResource(R.string.habits_cell_future, date)
        fraction == null -> stringResource(R.string.habits_cell_empty, date)
        else -> pluralStringResource(R.plurals.habits_cell, active, date, done.roundToInt(), active)
    }.let { if (full) stringResource(R.string.habits_cell_perfect, it) else it }
    val lightTheme = isLightTheme()
    // Days that already happened stand out; future days are a faded gray (request of 11/12).
    val colors = MaterialTheme.colorScheme
    val background = if (future) colors.surfaceContainerLow.copy(alpha = 0.5f) else shade
    Box(
        Modifier
            .size(size)
            .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
            // Sprint 8: the streak (days in a row with at least one habit) is joined by a gold link to the next day.
            .then(if (day in state.streakDays && day.plusDays(1) in state.streakDays && day.dayOfWeek != java.time.DayOfWeek.SATURDAY)
                Modifier.streakLink(lightTheme, horizontal = true) else Modifier)
            // Sprint 7 (request of 12/12): a perfect day gets a shining gold ring; the square stays green inside.
            .then(if (full) Modifier.goldRing(shape, 2.5.dp, lightTheme, shine, { boost.value }, skin.ringColors) else Modifier)
            .clip(shape)
            .background(background)
            .then(
                when {
                    isSelected -> Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, shape)
                    isToday -> Modifier.border(2.dp, green, shape)
                    !future -> Modifier.border(1.dp, colors.outline.copy(alpha = 0.35f), shape)
                    else -> Modifier
                },
            )
            .clickable(enabled = !future, role = Role.Button) { onSelect(day) }
            .semantics { contentDescription = description; selected = isSelected },
    ) {
        // Sprint 8: in round or cut shapes (planets, gears, stars…) the number sits in the middle.
        val numberOnGreen = level > 0
        Text(
            day.dayOfMonth.toString(),
            if (skin.numberCentered) Modifier.align(Alignment.Center) else Modifier.align(Alignment.TopStart).padding(start = 4.dp, top = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = when {
                numberOnGreen -> onGreen(shade)
                future -> colors.outline.copy(alpha = 0.45f)
                else -> colors.onSurface
            },
        )
    }
}

@Composable
private fun DayTitle(state: HabitsUiState) {
    val title = if (state.selected == state.today) stringResource(R.string.habits_today)
        else state.selected.format(dayFormat).replaceFirstChar { it.titlecase(ptBr) }
    AnimatedContent(targetState = title, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(200)) },
        label = "dayTitle") { text ->
        Text(text, Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.titleSmall, color = AppMode.HABITS.accent())
    }
}

@Composable
private fun HabitRow(
    habit: HabitEntity,
    done: Boolean,
    enabled: Boolean,
    inGoal: Boolean,
    onDoneChange: (Boolean) -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onAttach: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Checkbox) { onDoneChange(!done) }.padding(start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = done, onCheckedChange = null, enabled = enabled, modifier = Modifier.padding(12.dp),
            colors = CheckboxDefaults.colors(checkedColor = AppMode.HABITS.accent()))
        Text(habit.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        if (inGoal) {
            Icon(painterResource(R.drawable.ic_target), contentDescription = stringResource(R.string.habits_in_goal),
                tint = AppMode.HABITS.accent(), modifier = Modifier.size(18.dp))
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.habits_options, habit.name))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.habits_attach)) }, onClick = { menu = false; onAttach() })
                DropdownMenuItem(text = { Text(stringResource(R.string.habits_rename)) }, onClick = { menu = false; onRename() })
                DropdownMenuItem(text = { Text(stringResource(R.string.habits_delete)) }, onClick = { menu = false; onDelete() })
            }
        }
    }
}

@Composable
private fun EmptyHabits(onAdd: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.habits_empty_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.habits_empty_text), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        val green = AppMode.HABITS.accent()
        Button(onClick = onAdd, colors = ButtonDefaults.buttonColors(containerColor = green, contentColor = onGreen(green))) {
            Text(stringResource(R.string.habits_add))
        }
    }
}

@Composable
private fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, singleLine = true,
                label = { Text(stringResource(R.string.habits_name)) })
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.habits_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Text and icons on the habits green: white on the dark green (light theme), dark green on the light one (dark theme). */
private fun onGreen(green: Color): Color = if (green.luminance() > 0.5f) Color(0xFF0B3D12) else Color.White

/**
 * Sprint 10: "Novo hábito" as a bottom sheet: the name, suggestions that fill it, a preview of how the day's
 * square splits among the habits, and the option to attach the new habit to a goal right after creating it.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun NewHabitSheet(activeToday: Int, onDismiss: () -> Unit, onCreate: (String, Boolean) -> Unit) {
    var name by remember { mutableStateOf("") }
    var attach by remember { mutableStateOf(false) }
    val green = AppMode.HABITS.accent()
    val suggestions = listOf(
        "📖" to R.string.habits_suggestion_read, "🏋️" to R.string.habits_suggestion_train, "💧" to R.string.habits_suggestion_water,
        "🧘" to R.string.habits_suggestion_meditate, "🛏️" to R.string.habits_suggestion_sleep, "✍️" to R.string.habits_suggestion_write,
    ).map { (emoji, id) -> emoji to stringResource(id) }
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.habits_new_title), style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.habits_name)) }, textStyle = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.habits_suggestions), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                suggestions.forEach { (emoji, label) ->
                    androidx.compose.material3.SuggestionChip(onClick = { name = label }, label = { Text("$emoji  $label") })
                }
            }
            // Preview: with the new habit, each one done makes the day's square one shade darker (Sprint 11).
            val total = activeToday + 1
            val shades = habitShades()
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(green.copy(alpha = 0.10f)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..minOf(total, 4)).forEach { step ->
                        val share = step.toFloat() / minOf(total, 4)
                        Box(Modifier.size(28.dp).clip(RoundedCornerShape(7.dp)).background(shades[HabitProgress.level(share)]))
                    }
                }
                Text(if (total == 1) stringResource(R.string.habits_preview_one)
                    else stringResource(R.string.habits_preview, total, "1/$total"),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .toggleable(attach, role = Role.Switch) { attach = it }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_target), contentDescription = null, tint = green, modifier = Modifier.padding(end = 12.dp).size(22.dp))
                Text(stringResource(R.string.habits_attach_after), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.habits_optional), Modifier.padding(end = 8.dp), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                androidx.compose.material3.Switch(attach, onCheckedChange = null,
                    colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = green))
            }
            Button(onClick = { onCreate(name, attach) }, enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = green, contentColor = onGreen(green))) {
                Text(stringResource(R.string.habits_create), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
