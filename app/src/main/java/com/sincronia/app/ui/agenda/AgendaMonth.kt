package com.sincronia.app.ui.agenda

import com.sincronia.app.core.database.EventEntity
import java.time.LocalDate
import java.time.ZoneId

/**
 * Sprint 10: pure rules of the Agenda month calendar (request of 14/12: a calendar in blocks, like Hábitos,
 * with the "Dia importante" highlight). Kept apart from Room and Compose so they can be unit tested.
 */
object AgendaMonth {
    /** The ring stops growing at 3 important events on the same day. */
    const val MAX_LEVEL = 3

    /** Key of an event in the set of important ones: the same local id can exist in two accounts. */
    fun key(event: EventEntity): String = key(event.accountId, event.localId)
    fun key(accountId: String, localId: String): String = "$accountId:$localId"

    /** True when [event] happens on [day]: all-day ones by date (end exclusive), timed ones by instant. */
    fun covers(event: EventEntity, day: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Boolean = if (event.allDay) {
        event.startDate != null && event.endDate != null && event.startDate <= day && event.endDate > day
    } else {
        val start = day.atStartOfDay(zone).toInstant()
        val end = day.plusDays(1).atStartOfDay(zone).toInstant()
        event.startAt != null && event.endAt != null && event.startAt < end && event.endAt > start
    }

    /** The important events of [day], cancelled ones out, by title. */
    fun importantOn(day: LocalDate, events: List<EventEntity>, important: Set<String>, zone: ZoneId = ZoneId.systemDefault()): List<EventEntity> =
        events.filter { it.status != "cancelled" && key(it) in important && covers(it, day, zone) }.sortedBy { it.title }

    /** 0 (no ring) to [MAX_LEVEL]: one step per important event of the day. */
    fun level(day: LocalDate, events: List<EventEntity>, important: Set<String>, zone: ZoneId = ZoneId.systemDefault()): Int =
        importantOn(day, events, important, zone).size.coerceAtMost(MAX_LEVEL)

    /** Accounts with something on [day] (one dot per account, in its color). */
    fun accountsOn(day: LocalDate, events: List<EventEntity>, taskDays: Map<String, Set<LocalDate>>, zone: ZoneId = ZoneId.systemDefault()): Set<String> =
        events.filter { it.status != "cancelled" && covers(it, day, zone) }.mapTo(LinkedHashSet()) { it.accountId } +
            taskDays.filterValues { day in it }.keys
}
