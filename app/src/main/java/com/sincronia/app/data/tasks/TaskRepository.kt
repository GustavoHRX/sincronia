package com.sincronia.app.data.tasks

import com.sincronia.app.core.database.TaskDao
import com.sincronia.app.core.database.TaskListDao
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import com.sincronia.app.core.database.TaskEntity
import com.sincronia.app.data.mergeAccounts
import javax.inject.Inject
import kotlinx.coroutines.flow.map

/** Tasks of every connected account together (Sprint 2); lists stay per account. */
class TaskRepository @Inject constructor(private val tasks: TaskDao, private val lists: TaskListDao) {
    /** Lists of all accounts, in slot order (the order of [accountIds]), default list first. */
    fun lists(accountIds: List<String>) = accountIds.mergeAccounts { lists.observeAll(it) }

    fun day(accountIds: List<String>, date: LocalDate) = accountIds.mergeAccounts { tasks.observeDay(it, date) }
        .map { list -> list.sortedWith(compareBy<TaskEntity, String?>(nullsLast()) { it.position }.thenBy { it.title }) }

    fun week(accountIds: List<String>, first: LocalDate) = accountIds.mergeAccounts { tasks.observeRange(it, first, first.plusDays(7)) }

    /** Sprint 10: tasks due from [from] to [toExclusive] (month calendar of the Agenda). */
    fun range(accountIds: List<String>, from: LocalDate, toExclusive: LocalDate) = accountIds.mergeAccounts { tasks.observeRange(it, from, toExclusive) }

    /** A list belongs to one account. */
    fun list(accountId: String, listId: String) =
        tasks.observeList(accountId, listId, Instant.now().minus(7, ChronoUnit.DAYS))

    /** Not completed and due before [today]; tasks without a date never become overdue. */
    fun overdue(accountIds: List<String>, today: LocalDate) = accountIds.mergeAccounts { tasks.observeOverdue(it, today) }
        .map { list -> list.sortedWith(compareBy<TaskEntity> { it.dueDate }.thenBy(nullsLast()) { it.position }.thenBy { it.title }) }

    /** Completed during the local day [date] in [zone]. */
    fun completedOn(accountIds: List<String>, date: LocalDate, zone: ZoneId = ZoneId.systemDefault()) =
        accountIds.mergeAccounts {
            tasks.observeCompletedBetween(it, date.atStartOfDay(zone).toInstant(), date.plusDays(1).atStartOfDay(zone).toInstant())
        }.map { list -> list.sortedWith(compareByDescending<TaskEntity> { it.completedAt }.thenBy { it.title }) }
}
