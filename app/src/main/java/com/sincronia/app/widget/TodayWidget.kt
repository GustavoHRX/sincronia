package com.sincronia.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.currentState
import com.sincronia.app.core.database.HabitCheckEntity
import java.time.LocalDate
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.LocalSize
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.sincronia.app.MainActivity
import com.sincronia.app.R
import com.sincronia.app.data.settings.AppMode
import com.sincronia.app.ui.theme.DarkColorScheme
import com.sincronia.app.ui.theme.LightColorScheme
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.first

private val colors = ColorProviders(light = LightColorScheme, dark = DarkColorScheme)
private val ptBr = Locale.forLanguageTag("pt-BR")
private val dateFormat = DateTimeFormatter.ofPattern("EEE, d 'de' MMM", ptBr)
private val hourFormat = DateTimeFormatter.ofPattern("HH:mm")

/** Sprint 9: the "Hoje" home screen widget. Data is read again on every update (see [WidgetRefresher]). */
class TodayWidget : GlanceAppWidget() {
    // Exact: the content knows its height and shows only the rows that fit (see TodayWidgetPlanner.visibleRows).
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val today = context.widgetEntryPoint().todayFlow()
        val initial = today.first()
        provideContent {
            val state by today.collectAsState(initial)
            GlanceTheme(colors = colors) { TodayContent(state) }
        }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = TodayWidget()
}

private fun openApp(context: Context, mode: AppMode) = actionStartActivity(
    Intent(context, MainActivity::class.java)
        .putExtra(MainActivity.EXTRA_OPEN_MODE, mode.name)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
)

@Composable
private fun TodayContent(state: TodayWidgetState) {
    val context = LocalContext.current
    val c = GlanceTheme.colors
    // Sprint 9b: each widget remembers its tab (Glance state of that widget); Agenda by default.
    val habitsTab = currentState<Preferences>()[TAB_KEY] == TAB_HABITS
    Column(
        GlanceModifier.fillMaxSize().appWidgetBackground().background(c.widgetBackground).cornerRadius(20.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val mode = if (habitsTab) AppMode.HABITS else AppMode.AGENDA
            Row(GlanceModifier.defaultWeight().clickable(openApp(context, mode)), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    context.getString(if (habitsTab) R.string.widget_tab_habits else R.string.widget_today),
                    style = TextStyle(color = c.primary, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                )
                Text(" · " + state.date.format(dateFormat), maxLines = 1, style = TextStyle(color = c.onSurfaceVariant, fontSize = 13.sp))
            }
            // The button shows the other tab and switches the widget itself (it does not open the app).
            val label = when {
                habitsTab -> context.getString(R.string.widget_tab_agenda)
                state.habitsTotal > 0 -> context.getString(R.string.widget_habits, state.habitsDone, state.habitsTotal)
                else -> context.getString(R.string.widget_tab_habits)
            }
            Box(
                GlanceModifier.background(c.secondaryContainer).cornerRadius(12.dp).padding(horizontal = 10.dp, vertical = 4.dp)
                    .clickable(actionRunCallback<SwitchTabAction>(actionParametersOf(SwitchTabAction.tabKey to
                        if (habitsTab) TAB_AGENDA else TAB_HABITS))),
            ) {
                Text(label, style = TextStyle(color = c.onSecondaryContainer, fontSize = 12.sp, fontWeight = FontWeight.Medium))
            }
        }
        Spacer(GlanceModifier.height(6.dp))
        when {
            !state.signedIn -> Message(context.getString(R.string.widget_signed_out), context)
            habitsTab -> HabitsTab(state)
            state.rows.isEmpty() -> Message(context.getString(R.string.widget_empty), context)
            else -> {
                // A plain column, not a LazyColumn: a scrolling list makes every row a nested widget view, which
                // made the launcher stutter on the page of the widget. What does not fit goes to the "+N" line.
                val available = LocalSize.current.height.value - HEADER_DP
                val shown = TodayWidgetPlanner.visibleRows(state.rows.size, available, AGENDA_ROW_DP, MORE_DP)
                Column(GlanceModifier.fillMaxWidth()) {
                    state.rows.take(shown).forEach { row ->
                        when (row) {
                            is WidgetRow.Event -> EventRow(row)
                            is WidgetRow.Task -> TaskRow(row)
                        }
                    }
                    MoreLine(state.rows.size - shown + state.hiddenRows, AppMode.AGENDA)
                }
            }
        }
    }
}

/** Sprint 9b: summary of the Hábitos screen: today's progress, the month average and today's habits to mark. */
@Composable
private fun HabitsTab(state: TodayWidgetState) {
    val context = LocalContext.current
    val c = GlanceTheme.colors
    if (state.habits.isEmpty()) {
        Text(
            context.getString(R.string.widget_habits_empty),
            modifier = GlanceModifier.fillMaxWidth().padding(vertical = 8.dp).clickable(openApp(context, AppMode.HABITS)),
            style = TextStyle(color = c.onSurfaceVariant, fontSize = 14.sp),
        )
        return
    }
    Row(GlanceModifier.fillMaxWidth().clickable(openApp(context, AppMode.HABITS)), verticalAlignment = Alignment.CenterVertically) {
        Text(
            context.getString(R.string.widget_habits_today, state.habitsDone, state.habitsTotal),
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(color = c.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium),
        )
        if (state.monthAverage != null) {
            Text(
                context.getString(R.string.widget_month_average, state.monthAverage),
                style = TextStyle(color = c.onSurfaceVariant, fontSize = 12.sp),
            )
        }
    }
    Spacer(GlanceModifier.height(4.dp))
    LinearProgressIndicator(
        progress = state.habitsDone.toFloat() / state.habitsTotal,
        modifier = GlanceModifier.fillMaxWidth().height(6.dp).padding(end = 8.dp),
        color = c.primary,
        backgroundColor = c.surfaceVariant,
    )
    Spacer(GlanceModifier.height(2.dp))
    val available = LocalSize.current.height.value - HEADER_DP - HABITS_SUMMARY_DP
    val shown = TodayWidgetPlanner.visibleRows(state.habits.size, available, HABIT_ROW_DP, MORE_DP)
    Column(GlanceModifier.fillMaxWidth()) {
        state.habits.take(shown).forEach { habit ->
            Row(GlanceModifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                CheckBox(
                    checked = habit.done,
                    onCheckedChange = actionRunCallback<ToggleHabitAction>(
                        actionParametersOf(ToggleHabitAction.habitKey to habit.id, ToggleHabitAction.doneKey to !habit.done),
                    ),
                )
                Text(
                    habit.name,
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight().clickable(openApp(context, AppMode.HABITS)),
                    style = TextStyle(color = if (habit.done) c.onSurfaceVariant else c.onSurface, fontSize = 14.sp),
                )
            }
        }
        MoreLine(state.habits.size - shown, AppMode.HABITS)
    }
}

/** "+ N itens no app", opening the app; nothing when every row is shown. */
@Composable
private fun MoreLine(hidden: Int, mode: AppMode) {
    if (hidden <= 0) return
    val context = LocalContext.current
    Text(
        context.resources.getQuantityString(R.plurals.widget_more, hidden, hidden),
        modifier = GlanceModifier.fillMaxWidth().padding(vertical = 6.dp).clickable(openApp(context, mode)),
        style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 13.sp),
    )
}

@Composable
private fun Message(text: String, context: Context) {
    Text(
        text,
        modifier = GlanceModifier.fillMaxWidth().padding(vertical = 8.dp).clickable(openApp(context, AppMode.AGENDA)),
        style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 14.sp),
    )
}

@Composable
private fun EventRow(row: WidgetRow.Event) {
    val context = LocalContext.current
    val c = GlanceTheme.colors
    val time = when {
        row.startsBefore && row.end != null -> context.getString(R.string.widget_until, row.end.format(hourFormat))
        row.start == null -> context.getString(R.string.widget_all_day)
        row.end == null -> row.start.format(hourFormat)
        else -> row.start.format(hourFormat) + " – " + row.end.format(hourFormat)
    }
    Row(
        GlanceModifier.fillMaxWidth().padding(vertical = 5.dp).clickable(openApp(context, AppMode.AGENDA)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(GlanceModifier.width(4.dp).height(32.dp).background(c.primary).cornerRadius(2.dp)) {}
        Spacer(GlanceModifier.width(10.dp))
        Column(GlanceModifier.defaultWeight()) {
            Text(row.title, maxLines = 1, style = TextStyle(color = c.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium))
            Text(time, maxLines = 1, style = TextStyle(color = c.onSurfaceVariant, fontSize = 12.sp))
        }
    }
}

@Composable
private fun TaskRow(row: WidgetRow.Task) {
    val context = LocalContext.current
    val c = GlanceTheme.colors
    val detail = when {
        row.overdue -> context.getString(R.string.widget_overdue)
        row.time != null -> context.getString(R.string.widget_task_time, row.time.format(hourFormat))
        else -> null
    }
    Row(GlanceModifier.fillMaxWidth().padding(top = 1.dp, bottom = 1.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        CheckBox(
            checked = false,
            onCheckedChange = actionRunCallback<CompleteTaskAction>(
                actionParametersOf(CompleteTaskAction.accountKey to row.accountId, CompleteTaskAction.taskKey to row.localId),
            ),
        )
        Column(GlanceModifier.defaultWeight().clickable(openApp(context, AppMode.AGENDA))) {
            Text(row.title, maxLines = 1, style = TextStyle(color = c.onSurface, fontSize = 14.sp))
            if (detail != null) {
                Text(detail, maxLines = 1, style = TextStyle(color = if (row.overdue) c.error else c.onSurfaceVariant, fontSize = 12.sp))
            }
        }
        if (row.xp != null) {
            Text(
                context.getString(R.string.widget_xp, row.xp),
                modifier = GlanceModifier.padding(start = 6.dp),
                style = TextStyle(color = c.tertiary, fontSize = 11.sp, fontWeight = FontWeight.Bold),
            )
        }
    }
}

// Heights used to decide how many rows fit (measured on the emulator, rounded up so nothing is cut).
private const val HEADER_DP = 12f + 28f + 6f + 6f // top padding, title, gap; the last row may use half of the bottom padding
private const val HABITS_SUMMARY_DP = 27f
private const val AGENDA_ROW_DP = 45f
private const val HABIT_ROW_DP = 31f
private const val MORE_DP = 30f

private val TAB_KEY = stringPreferencesKey("tab")
private const val TAB_AGENDA = "agenda"
private const val TAB_HABITS = "habits"

/** Sprint 9b: switches the widget between Agenda and Hábitos, without opening the app. */
class SwitchTabAction : androidx.glance.appwidget.action.ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val tab = parameters[tabKey] ?: return
        updateAppWidgetState(context, glanceId) { it[TAB_KEY] = tab }
        TodayWidget().update(context, glanceId)
    }

    companion object {
        val tabKey = ActionParameters.Key<String>("tab")
    }
}

/** Sprint 9b: marks or unmarks a habit for today, like the Hábitos screen (the XP follows the checks). */
class ToggleHabitAction : androidx.glance.appwidget.action.ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val habitId = parameters[habitKey] ?: return
        val done = parameters[doneKey] ?: return
        val dao = context.widgetEntryPoint().database().habitDao()
        val today = LocalDate.now()
        if (done) dao.check(HabitCheckEntity(habitId, today)) else dao.uncheck(habitId, today)
        TodayWidget().update(context, glanceId)
    }

    companion object {
        val habitKey = ActionParameters.Key<Long>("habitId")
        val doneKey = ActionParameters.Key<Boolean>("done")
    }
}

/** Completes a task straight from the widget, through the same path as the app (outbox + XP). */
class CompleteTaskAction : androidx.glance.appwidget.action.ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val account = parameters[accountKey] ?: return
        val localId = parameters[taskKey] ?: return
        val entry = context.widgetEntryPoint()
        val task = entry.database().taskDao().byLocalId(account, localId) ?: return
        if (task.status != "completed") entry.edits().setCompleted(task, true)
        TodayWidget().update(context, glanceId)
    }

    companion object {
        val accountKey = ActionParameters.Key<String>("accountId")
        val taskKey = ActionParameters.Key<String>("taskLocalId")
    }
}
