package com.sincronia.app.data.calendar

import com.sincronia.app.core.database.EventDao
import com.sincronia.app.core.database.EventEntity
import com.sincronia.app.data.mergeAccounts
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Events of every connected account together (Sprint 2). */
class EventRepository @Inject constructor(private val dao: EventDao) {
    fun day(accountIds: List<String>, date: LocalDate): Flow<List<EventEntity>> {
        val start = date.atStartOfDay(ZoneId.systemDefault()).toInstant()
        val end = date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant()
        // Same order as the query: all-day first, then by start and title.
        return accountIds.mergeAccounts { dao.observeDay(it, date, start, end) }
            .map { list -> list.sortedWith(compareByDescending<EventEntity> { it.allDay }.thenBy { it.startAt }.thenBy { it.title }) }
    }

    fun week(accountIds: List<String>, first: LocalDate): Flow<List<EventEntity>> = accountIds.mergeAccounts {
        dao.observeRange(it, first, first.plusDays(7),
            first.atStartOfDay(ZoneId.systemDefault()).toInstant(),
            first.plusDays(7).atStartOfDay(ZoneId.systemDefault()).toInstant())
    }

    /** Sprint 10: events from [from] to [toExclusive], for the month calendar of the Agenda. */
    fun range(accountIds: List<String>, from: LocalDate, toExclusive: LocalDate): Flow<List<EventEntity>> = accountIds.mergeAccounts {
        dao.observeRange(it, from, toExclusive,
            from.atStartOfDay(ZoneId.systemDefault()).toInstant(),
            toExclusive.atStartOfDay(ZoneId.systemDefault()).toInstant())
    }
}
