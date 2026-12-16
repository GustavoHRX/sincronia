package com.sincronia.app.ui.goals

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.sincronia.app.R
import com.sincronia.app.core.database.GoalEntity
import com.sincronia.app.data.settings.AppMode
import com.sincronia.app.ui.components.AnimatedItem
import com.sincronia.app.ui.components.slideSideways
import com.sincronia.app.ui.levels.LocalSkin
import com.sincronia.app.ui.shell.accent
import com.sincronia.app.ui.theme.GoldDeep
import com.sincronia.app.ui.theme.GoldLight
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ptBr = Locale.forLanguageTag("pt-BR")
private val monthFormat = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", ptBr)
private val dayFormat = DateTimeFormatter.ofPattern("d 'de' MMMM", ptBr)

/** Text and icons on the gold of the Metas buttons (dark brown, AA on amber). */
val OnGold = Color(0xFF3E2E00)

/** Gradient of the Metas bars and buttons: amber to light gold (request of 12/12). */
val GoldBrush: Brush get() = Brush.horizontalGradient(listOf(GoldDeep, GoldLight))

/**
 * Sprint 7: the Metas mode. Goals in cards with the times done of each attached habit, the percentage and
 * how the goal is doing; sections Ativas and Batidas, archived goals folded. Arrows show earlier months
 * (monthly goals keep a result per month).
 */
@Composable
fun GoalsScreen(onOpenGoal: (Long?) -> Unit, onGoHabits: () -> Unit, viewModel: GoalsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsState()
    var showArchived by remember { mutableStateOf(false) }
    val noHabits = state.loaded && state.data.habits.isEmpty()
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item(key = "month") { MonthHeader(state, viewModel::previousMonth, viewModel::nextMonth) }
            when {
                noHabits && state.data.goals.isEmpty() -> item(key = "need-habit") { AnimatedItem { NeedHabit(onGoHabits) } }
                state.loaded && state.data.goals.isEmpty() -> item(key = "empty") { AnimatedItem { EmptyGoals { onOpenGoal(null) } } }
                state.loaded -> {
                    if (state.active.isNotEmpty()) {
                        item(key = "h-active") { AnimatedItem { SectionTitle(stringResource(R.string.goals_section_active)) } }
                        items(state.active, key = { "goal-${it.first.id}" }) { (goal, progress) ->
                            AnimatedItem { GoalCard(goal, progress, state) { onOpenGoal(goal.id) } }
                        }
                    }
                    if (state.met.isNotEmpty()) {
                        item(key = "h-met") { AnimatedItem { SectionTitle(stringResource(R.string.goals_section_met)) } }
                        items(state.met, key = { "goal-${it.first.id}" }) { (goal, progress) ->
                            AnimatedItem { GoalCard(goal, progress, state) { onOpenGoal(goal.id) } }
                        }
                    }
                    if (state.archived.isNotEmpty()) {
                        item(key = "h-archived") {
                            AnimatedItem {
                                TextButton(onClick = { showArchived = !showArchived }, Modifier.padding(horizontal = 8.dp)) {
                                    Text(stringResource(R.string.goals_section_archived, state.archived.size) + if (showArchived) "  ▴" else "  ▾",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        if (showArchived) {
                            items(state.archived, key = { "goal-${it.first.id}" }) { (goal, progress) ->
                                AnimatedItem { GoalCard(goal, progress, state, faded = true) { onOpenGoal(goal.id) } }
                            }
                        }
                    }
                }
            }
        }
        if (!noHabits) {
            FloatingActionButton(
                onClick = { onOpenGoal(null) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                containerColor = GoldDeep,
                contentColor = OnGold,
            ) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.goals_new))
            }
        }
    }
}

@Composable
private fun MonthHeader(state: GoalsUiState, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious) {
            Icon(painterResource(R.drawable.ic_chevron_left), contentDescription = stringResource(R.string.goals_month_prev))
        }
        AnimatedContent(
            targetState = state.month,
            transitionSpec = { slideSideways(forward = targetState > initialState) },
            modifier = Modifier.weight(1f),
            label = "goalsMonth",
        ) { month ->
            Text(month.atDay(1).format(monthFormat).replaceFirstChar { it.titlecase(ptBr) },
                Modifier.fillMaxWidth().semantics { heading() }, style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center)
        }
        IconButton(onClick = onNext, enabled = state.canGoForward) {
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = stringResource(R.string.goals_month_next))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall, color = AppMode.GOALS.accent())
}

/** Situation of a goal in words: "Faltam 5 vezes", "Meta batida em 9 de dezembro"... */
@Composable
fun goalStatusText(progress: GoalProgress.Progress): String = when (progress.status) {
    GoalProgress.Status.IN_PROGRESS -> (progress.target - progress.done).let { pluralStringResource(R.plurals.goals_missing, it, it) }
    GoalProgress.Status.MET -> progress.metOn?.let { stringResource(R.string.goals_met_on, it.format(dayFormat)) }
        ?: stringResource(R.string.goals_met)
    GoalProgress.Status.MISSED -> stringResource(R.string.goals_missed)
    GoalProgress.Status.NOT_STARTED -> stringResource(R.string.goals_not_started)
    GoalProgress.Status.NO_HABITS -> stringResource(R.string.goals_no_habits)
}

@Composable
private fun GoalCard(goal: GoalEntity, progress: GoalProgress.Progress, state: GoalsUiState, faded: Boolean = false, onClick: () -> Unit) {
    val met = progress.status == GoalProgress.Status.MET
    val status = goalStatusText(progress)
    val description = stringResource(R.string.goals_card_description, goal.title, progress.done, progress.target, progress.percent, status)
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clickable(onClick = onClick)
            .clearAndSetSemantics { contentDescription = description },
        // Sprint 8: the card shape comes from the theme.
        shape = LocalSkin.current.style.cardShape,
        // A met goal gets the gold edge, the prize of the Metas mode.
        border = if (met) BorderStroke(2.dp, GoldBrush) else null,
        colors = CardDefaults.cardColors(
            containerColor = if (faded) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(goal.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(if (GoalPeriod.of(goal) == GoalPeriod.MONTHLY) R.string.goals_period_monthly else R.string.goals_period_open),
                    style = MaterialTheme.typography.labelMedium, color = AppMode.GOALS.accent(),
                )
            }
            ProgressBar(progress.done.toFloat() / progress.target.coerceAtLeast(1), GoldBrush)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.goals_count, progress.done, progress.target, progress.percent),
                    Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Text(status, style = MaterialTheme.typography.bodySmall,
                    color = if (met) AppMode.GOALS.accent() else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            progress.habits.forEach { count ->
                Text(
                    stringResource(R.string.goals_habit_count, state.data.habitName(count.habitId), count.done.coerceAtMost(count.target), count.target) +
                        if (count.reached) "  ✓" else "",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Sprint 7: thin rounded bar that fills (with an animation) in the color of the screen it is on. */
@Composable
fun ProgressBar(fraction: Float, fill: Brush, height: androidx.compose.ui.unit.Dp = 10.dp) {
    val value by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(700), label = "goalBar")
    Box(Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(height / 2)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(value).background(fill))
    }
}

@Composable
private fun EmptyGoals(onNew: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.goals_empty_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.goals_empty_text), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Button(onClick = onNew, colors = ButtonDefaults.buttonColors(containerColor = GoldDeep, contentColor = OnGold)) {
            Text(stringResource(R.string.goals_new))
        }
    }
}

@Composable
private fun NeedHabit(onGoHabits: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.goals_need_habit_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.goals_need_habit_text), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Button(onClick = onGoHabits, colors = ButtonDefaults.buttonColors(containerColor = GoldDeep, contentColor = OnGold)) {
            Text(stringResource(R.string.goals_go_habits))
        }
    }
}
