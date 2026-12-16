package com.sincronia.app.widget

import android.content.Context
import com.sincronia.app.core.database.AppDatabase
import com.sincronia.app.data.ActiveAccount
import com.sincronia.app.data.calendar.EventRepository
import com.sincronia.app.data.edit.EditRepository
import com.sincronia.app.data.mergeAccounts
import com.sincronia.app.data.tasks.TaskRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.Instant
import java.time.ZoneId
import com.sincronia.app.core.database.EventEntity
import com.sincronia.app.core.database.TaskEntity
import java.time.LocalTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** Sprint 9: Glance classes are not created by Hilt, so they reach the app graph through this entry point. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun database(): AppDatabase
    fun activeAccount(): ActiveAccount
    fun events(): EventRepository
    fun tasks(): TaskRepository
    fun edits(): EditRepository
}

internal fun Context.widgetEntryPoint(): WidgetEntryPoint =
    EntryPointAccessors.fromApplication(applicationContext, WidgetEntryPoint::class.java)

/**
 * Everything the widget shows, live: a Glance session recomposes on new values but does not run
 * `provideGlance` again, so the data has to be a Flow collected inside the content.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun WidgetEntryPoint.todayFlow(zone: ZoneId = ZoneId.systemDefault()): Flow<TodayWidgetState> {
    val db = database()
    // Ticks at every minute boundary: ended events leave and the day turns after midnight while a session is open.
    val clock = flow {
        while (true) {
            val now = Instant.now()
            emit(now)
            delay(MINUTE_MILLIS - now.toEpochMilli() % MINUTE_MILLIS)
        }
    }
    val days = clock.map { it.atZone(zone).toLocalDate() }.distinctUntilChanged()
    return combine(activeAccount().ids, days) { ids, date -> ids to date }.flatMapLatest { (ids, date) ->
        val items: Flow<AccountItems> = if (ids.isEmpty()) flowOf(AccountItems()) else combine(
            events().day(ids, date),
            tasks().overdue(ids, date),
            tasks().day(ids, date),
            ids.mergeAccounts { db.alarmDao().observeTaskTimes(it) },
        ) { events, overdue, today, times ->
            AccountItems(events, overdue, today, times.mapNotNull { a -> a.localTime?.let { a.itemLocalId to it } }.toMap())
        }
        combine(items, db.xpDao().observeTaskValues(), db.habitDao().observeHabits(), db.habitDao().observeChecks(date.withDayOfMonth(1), date), clock) {
                account, xp, habits, checks, now ->
            TodayWidgetPlanner.build(
                date = date, now = now, zone = zone, signedIn = ids.isNotEmpty(),
                events = account.events, overdue = account.overdue, todayTasks = account.today, taskTimes = account.times,
                taskXp = xp.associate { it.taskLocalId to it.value }, habits = habits, checks = checks,
            )
        }
    }.distinctUntilChanged()
}

private data class AccountItems(
    val events: List<EventEntity> = emptyList(),
    val overdue: List<TaskEntity> = emptyList(),
    val today: List<TaskEntity> = emptyList(),
    val times: Map<String, LocalTime> = emptyMap(),
)

private const val MINUTE_MILLIS = 60_000L
