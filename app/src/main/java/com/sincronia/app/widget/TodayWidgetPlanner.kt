package com.sincronia.app.widget

import com.sincronia.app.core.database.EventEntity
import com.sincronia.app.core.database.HabitCheckEntity
import com.sincronia.app.core.database.HabitEntity
import com.sincronia.app.core.database.TaskEntity
import com.sincronia.app.ui.habits.HabitProgress
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

/** Sprint 9: one row of the home screen widget. */
sealed interface WidgetRow {
    val key: String
    val title: String

    data class Event(
        override val key: String,
        override val title: String,
        /** Null for all-day events. */
        val start: LocalTime?,
        val end: LocalTime?,
        /** Started before today (shown as "até HH:mm"). */
        val startsBefore: Boolean = false,
    ) : WidgetRow

    data class Task(
        override val key: String,
        override val title: String,
        val accountId: String,
        val localId: String,
        /** Alarm time of the task, if any. */
        val time: LocalTime?,
        val overdue: Boolean,
        /** 5 or 10 XP paid when it is completed (Sprint 8 part 3); null when not drawn yet. */
        val xp: Int?,
    ) : WidgetRow
}

/** Sprint 9b: one habit of today in the Hábitos tab. */
data class WidgetHabit(val id: Long, val name: String, val done: Boolean)

data class TodayWidgetState(
    val date: LocalDate,
    /** False when nobody is signed in and demo mode is off. */
    val signedIn: Boolean,
    val rows: List<WidgetRow>,
    /** Rows left out by [TodayWidgetPlanner.MAX_ROWS]. */
    val hiddenRows: Int,
    val habitsDone: Int,
    val habitsTotal: Int,
    /** Sprint 9b: habits that count today, in the app's order. */
    val habits: List<WidgetHabit> = emptyList(),
    /** Sprint 9b: average of the month up to today, 0–100; null without habits. */
    val monthAverage: Int? = null,
)

/** Sprint 9: pure rules of the "Hoje" widget, kept apart from Glance and Room so they can be unit tested. */
object TodayWidgetPlanner {
    /** Keeps the RemoteViews small; the app shows the rest. */
    const val MAX_ROWS = 20

    /**
     * Order: overdue tasks, all-day events, tasks without time, then events and timed tasks by time.
     * Timed events that already ended leave the widget; the one happening now stays.
     * [checks] must cover the month of [date] (for the average); only today's count as done.
     */
    fun build(
        date: LocalDate,
        now: Instant,
        zone: ZoneId,
        signedIn: Boolean,
        events: List<EventEntity>,
        overdue: List<TaskEntity>,
        todayTasks: List<TaskEntity>,
        taskTimes: Map<String, LocalTime>,
        taskXp: Map<String, Int>,
        habits: List<HabitEntity>,
        checks: Collection<HabitCheckEntity>,
    ): TodayWidgetState {
        val (allDay, timed) = events.filter { it.status != CANCELLED }.partition { it.allDay }
        val dayStart = date.atStartOfDay(zone).toInstant()
        val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant()

        fun task(t: TaskEntity, late: Boolean) = WidgetRow.Task(
            key = "task:${t.accountId}:${t.localId}", title = t.title, accountId = t.accountId, localId = t.localId,
            time = if (late) null else taskTimes[t.localId], overdue = late, xp = taskXp[t.localId],
        )

        val timedRows = timed.filter { (it.endAt ?: it.startAt ?: Instant.MIN) > now }.map {
            val start = it.startAt ?: dayStart
            val end = it.endAt ?: start
            it.startAt to WidgetRow.Event(
                key = "event:${it.accountId}:${it.localId}", title = it.title,
                start = if (start < dayStart) null else start.atZone(zone).toLocalTime(),
                end = if (end >= dayEnd) null else end.atZone(zone).toLocalTime(),
                startsBefore = start < dayStart,
            )
        } + todayTasks.filter { it.localId in taskTimes }.map {
            date.atTime(taskTimes.getValue(it.localId)).atZone(zone).toInstant() to task(it, late = false)
        }

        val rows = overdue.map { task(it, late = true) } +
            allDay.sortedWith(compareBy<EventEntity> { it.startDate }.thenBy { it.title }).map {
                WidgetRow.Event("event:${it.accountId}:${it.localId}", it.title, start = null, end = null)
            } +
            todayTasks.filter { it.localId !in taskTimes }.map { task(it, late = false) } +
            timedRows.sortedWith(compareBy<Pair<Instant?, WidgetRow>> { it.first ?: Instant.MIN }.thenBy { it.second.title })
                .map { it.second }

        val active = HabitProgress.activeOn(date, habits)
        val activeIds = active.mapTo(HashSet()) { it.id }
        val doneToday = checks.filter { it.date == date }.mapTo(HashSet()) { it.habitId }
        return TodayWidgetState(
            date = date,
            signedIn = signedIn,
            rows = rows.take(MAX_ROWS),
            hiddenRows = (rows.size - MAX_ROWS).coerceAtLeast(0),
            habitsDone = doneToday.count { it in activeIds },
            habitsTotal = active.size,
            habits = active.map { WidgetHabit(it.id, it.name, it.id in doneToday) },
            monthAverage = HabitProgress.monthAverage(YearMonth.from(date), date, habits, checks)?.let { (it * 100).toInt() },
        )
    }

    /**
     * How many of [total] rows fit in [availableDp] of height. When some are left out, a "+N" line of
     * [moreDp] takes the place of the last ones. Showing only what fits keeps the widget a plain column
     * (no scrolling list), which is much lighter for the launcher to draw.
     */
    fun visibleRows(total: Int, availableDp: Float, rowDp: Float, moreDp: Float): Int {
        if (total <= 0 || rowDp <= 0f) return 0
        val all = (availableDp / rowDp).toInt()
        if (total <= all) return total
        return ((availableDp - moreDp) / rowDp).toInt().coerceIn(0, total)
    }

    private const val CANCELLED = "cancelled"
}
