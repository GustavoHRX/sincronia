package com.sincronia.app.ui.agenda

import com.sincronia.app.core.database.EventEntity
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgendaMonthTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val day = LocalDate.of(2026, 12, 19)
    private fun at(date: LocalDate, hour: Int) = date.atTime(hour, 0).atZone(zone).toInstant()
    private fun timed(id: String, date: LocalDate, from: Int, to: Int, account: String = "demo", status: String = "confirmed") =
        EventEntity(id, account, id, title = id, startAt = at(date, from), endAt = at(date, to), status = status)
    private fun allDay(id: String, start: LocalDate, end: LocalDate) =
        EventEntity(id, "demo", id, title = id, allDay = true, startDate = start, endDate = end)
    private fun keys(vararg ids: String) = ids.map { AgendaMonth.key("demo", it) }.toSet()

    @Test fun `level grows with each important event and stops at 3`() {
        val events = listOf(timed("a", day, 9, 10), timed("b", day, 12, 13), allDay("c", day, day.plusDays(1)), timed("d", day, 18, 19))
        assertEquals(0, AgendaMonth.level(day, events, emptySet(), zone))
        assertEquals(1, AgendaMonth.level(day, events, keys("a"), zone))
        assertEquals(2, AgendaMonth.level(day, events, keys("a", "c"), zone))
        assertEquals(3, AgendaMonth.level(day, events, keys("a", "b", "c", "d"), zone))
    }

    @Test fun `an important event spanning days marks each of them`() {
        val trip = allDay("viagem", day, day.plusDays(3))
        assertEquals(1, AgendaMonth.level(day.plusDays(2), listOf(trip), keys("viagem"), zone))
        assertEquals(0, AgendaMonth.level(day.plusDays(3), listOf(trip), keys("viagem"), zone))
    }

    @Test fun `cancelled events and other accounts do not count`() {
        val events = listOf(timed("a", day, 9, 10, status = "cancelled"), timed("b", day, 12, 13, account = "outra"))
        assertEquals(0, AgendaMonth.level(day, events, keys("a", "b"), zone))
        assertEquals(1, AgendaMonth.level(day, events, setOf(AgendaMonth.key("outra", "b")), zone))
    }

    @Test fun `important events of the day come by title`() {
        val events = listOf(timed("Casamento", day, 18, 23), timed("Aniversário", day, 12, 14), timed("Reunião", day, 9, 10))
        assertEquals(listOf("Aniversário", "Casamento"),
            AgendaMonth.importantOn(day, events, keys("Casamento", "Aniversário"), zone).map { it.title })
    }

    @Test fun `timed events cover the days they cross`() {
        val night = EventEntity("n", "demo", "n", title = "n", startAt = at(day, 22), endAt = at(day.plusDays(1), 2))
        assertTrue(AgendaMonth.covers(night, day, zone))
        assertTrue(AgendaMonth.covers(night, day.plusDays(1), zone))
        assertFalse(AgendaMonth.covers(night, day.plusDays(2), zone))
    }

    @Test fun `accounts on a day join events and tasks`() {
        val events = listOf(timed("a", day, 9, 10, account = "c1"))
        val tasks = mapOf("c2" to setOf(day), "c3" to setOf(day.plusDays(1)))
        assertEquals(setOf("c1", "c2"), AgendaMonth.accountsOn(day, events, tasks, zone))
    }
}
