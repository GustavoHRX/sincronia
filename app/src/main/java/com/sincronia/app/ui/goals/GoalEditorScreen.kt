package com.sincronia.app.ui.goals

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.sincronia.app.ui.theme.GoldLight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.sincronia.app.R
import com.sincronia.app.data.settings.AppMode
import com.sincronia.app.ui.shell.accent
import com.sincronia.app.ui.theme.GoldDeep

/** Sprint 7: full-screen editor of a goal, like the event editor. */
@Composable
fun GoalEditorScreen(onClose: () -> Unit, viewModel: GoalEditorViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(state.closed) { if (state.closed) onClose() }
    if (state.loading) return
    var confirmDelete by remember { mutableStateOf(false) }
    val gold = AppMode.GOALS.accent()

    // Sprint 10 (request of 14/12, option A): one screen in cards, with a sentence that sums the goal up.
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(GoldLight.copy(alpha = 0.7f), Color.Transparent)))
            .padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.goals_back)) }
            Text(stringResource(if (state.isNew) R.string.goals_editor_new else R.string.goals_editor_edit),
                style = MaterialTheme.typography.headlineSmall)
        }
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            EditorCard {
                OutlinedTextField(state.title, viewModel::setTitle, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(stringResource(R.string.goals_name)) }, textStyle = MaterialTheme.typography.titleMedium)
            }
            EditorCard {
                Text(stringResource(R.string.goals_habits_label), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.goals_habits_hint), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                state.habits.forEachIndexed { index, habit ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    val target = state.targets[habit.id]
                    Row(Modifier.fillMaxWidth().clickable(role = Role.Checkbox) { viewModel.setAttached(habit, target == null) }
                        .padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = target != null, onCheckedChange = null, modifier = Modifier.padding(end = 10.dp, top = 10.dp, bottom = 10.dp),
                            colors = CheckboxDefaults.colors(checkedColor = GoldDeep, checkmarkColor = OnGold))
                        Text(habit.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        if (target != null) Stepper(habit.name, target,
                            onMinus = { viewModel.changeTarget(habit, -1) }, onPlus = { viewModel.changeTarget(habit, 1) })
                    }
                }
                if (state.targets.isNotEmpty()) {
                    Text(stringResource(R.string.goals_times_in_period), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            EditorCard {
                Text(stringResource(R.string.goals_period_label), style = MaterialTheme.typography.titleSmall)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(GoalPeriod.MONTHLY to R.string.goals_period_monthly, GoalPeriod.OPEN to R.string.goals_period_open)
                        .forEachIndexed { index, (period, label) ->
                            SegmentedButton(selected = state.period == period, onClick = { viewModel.setPeriod(period) },
                                shape = SegmentedButtonDefaults.itemShape(index, 2),
                                colors = SegmentedButtonDefaults.colors(activeContainerColor = GoldDeep.copy(alpha = 0.35f))) {
                                Text(stringResource(label))
                            }
                        }
                }
                Text(stringResource(if (state.period == GoalPeriod.MONTHLY) R.string.goals_period_monthly_hint else R.string.goals_period_open_hint),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // The sentence: "Bater Treinar 12× e Beber água 20× todo mês."
            if (state.targets.isNotEmpty()) {
                val parts = state.habits.filter { it.id in state.targets }.map { "${it.name} ${state.targets.getValue(it.id)}×" }
                val joined = if (parts.size == 1) parts.first() else parts.dropLast(1).joinToString(", ") + stringResource(R.string.goals_and) + parts.last()
                Text(stringResource(if (state.period == GoalPeriod.MONTHLY) R.string.goals_summary_monthly else R.string.goals_summary_open, joined),
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(GoldLight.copy(alpha = 0.25f))
                        .border(1.dp, GoldDeep, RoundedCornerShape(14.dp)).padding(12.dp),
                    style = MaterialTheme.typography.bodyMedium)
            }

            when {
                state.title.isBlank() -> R.string.goals_need_name
                state.targets.isEmpty() -> R.string.goals_need_one_habit
                else -> null
            }?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }

            Button(onClick = viewModel::save, enabled = state.canSave, modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GoldDeep, contentColor = OnGold)) {
                Text(stringResource(if (state.isNew) R.string.goals_create else R.string.goals_save), style = MaterialTheme.typography.titleMedium)
            }
            state.goal?.let { goal ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { viewModel.setArchived(!goal.archived) }, Modifier.weight(1f)) {
                        Text(stringResource(if (goal.archived) R.string.goals_unarchive else R.string.goals_archive))
                    }
                    OutlinedButton(onClick = { confirmDelete = true }, Modifier.weight(1f)) {
                        Text(stringResource(R.string.goals_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Box(Modifier.height(24.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.goals_delete_title, state.title)) },
            text = { Text(stringResource(R.string.goals_delete_text)) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; viewModel.delete() }) { Text(stringResource(R.string.goals_delete)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun EditorCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
    }
}

/** − N + with round buttons; N is the number of times of the habit in the period. */
@Composable
private fun Stepper(habitName: String, target: Int, onMinus: () -> Unit, onPlus: () -> Unit) {
    val minusLabel = stringResource(R.string.goals_target_minus, habitName)
    val plusLabel = stringResource(R.string.goals_target_plus, habitName)
    val timesLabel = pluralStringResource(R.plurals.goals_target_times, target, target)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedIconButton(onClick = onMinus, enabled = target > GoalProgress.MIN_TARGET, modifier = Modifier.size(34.dp)) {
            Text("−", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { contentDescription = minusLabel })
        }
        Text(target.toString(), Modifier.widthIn(min = 28.dp).semantics { contentDescription = timesLabel },
            style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        FilledIconButton(onClick = onPlus, enabled = target < GoalProgress.MAX_TARGET, modifier = Modifier.size(34.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = GoldDeep, contentColor = OnGold)) {
            Text("+", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { contentDescription = plusLabel })
        }
    }
}
