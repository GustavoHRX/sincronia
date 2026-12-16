package com.sincronia.app.widget

import com.sincronia.app.core.database.EventEntity
import com.sincronia.app.core.database.HabitCheckEntity
import com.sincronia.app.core.database.HabitEntity
import com.sincronia.app.core.database.TaskEntity
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayWidgetPlannerTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val day = LocalDate.of(2026, 12, 14)
    private fun at(date: LocalDate, hour: Int, minute: Int = 0) = date.atTime(hour, minute).atZone(zone).toInstant()
    private fun timed(id: String, start: Instant, end: Instant, status: String = "confirmed") =
        EventEntity(id, "demo", id, title = id, startAt = start, endAt = end, status = status)
    private fun allDay(id: String) =
        EventEntity(id, "demo", id, title = id, allDay = true, startDate = day, endDate = day.plusDays(1))
    private fun task(id: String, due: LocalDate? = day) = TaskEntity(id, "demo", id, "personal", title = id, dueDate = due)

    private fun build(
        now: Instant = at(day, 10),
        events: List<EventEntity> = emptyList(),
        overdue: List<TaskEntity> = emptyList(),
        todayTasks: List<TaskEntity> = emptyList(),
        taskTimes: Map<String, LocalTime> = emptyMap(),
        taskXp: Map<String, Int> = emptyMap(),
        habits: List<HabitEntity> = emptyList(),
        checks: List<HabitCheckEntity> = emptyList(),
    ) = TodayWidgetPlanner.build(day, now, zone, true, events, overdue, todayTasks, taskTimes, taskXp, habits, checks)

    @Test fun `order is overdue, all-day events, tasks without time, then by time`() {
        val state = build(
            events = listOf(timed("reuniao", at(day, 14), at(day, 15)), allDay("feriado"), timed("cafe", at(day, 11), at(day, 12))),
            overdue = listOf(task("atrasada", day.minusDays(2))),
            todayTasks = listOf(task("sem hora"), task("com hora")),
            taskTimes = mapOf("com hora" to LocalTime.of(13, 0)),
        )
        assertEquals(listOf("atrasada", "feriado", "sem hora", "cafe", "com hora", "reuniao"), state.rows.map { it.title })
        val late = state.rows.first() as WidgetRow.Task
        assertTrue(late.overdue)
        assertEquals(LocalTime.of(13, 0), (state.rows[4] as WidgetRow.Task).time)
    }

    @Test fun `ended events leave, the one happening now stays`() {
        val state = build(
            now = at(day, 10, 30),
            events = listOf(timed("cedo", at(day, 8), at(day, 9)), timed("agora", at(day, 10), at(day, 11))),
        )
        assertEquals(listOf("agora"), state.rows.map { it.title })
        val now = state.rows.single() as WidgetRow.Event
        assertEquals(LocalTime.of(10, 0), now.start)
        assertEquals(LocalTime.of(11, 0), now.end)
    }

    @Test fun `cancelled events are not shown`() {
        assertTrue(build(events = listOf(timed("x", at(day, 14), at(day, 15), status = "cancelled"))).rows.isEmpty())
    }

    @Test fun `event crossing midnight shows only the side inside today`() {
        val fromYesterday = timed("noite", at(day.minusDays(1), 22), at(day, 11))
        val row = build(events = listOf(fromYesterday)).rows.single() as WidgetRow.Event
        assertTrue(row.startsBefore)
        assertNull(row.start)
        assertEquals(LocalTime.of(11, 0), row.end)

        val intoTomorrow = build(events = listOf(timed("festa", at(day, 22), at(day.plusDays(1), 2)))).rows.single() as WidgetRow.Event
        assertFalse(intoTomorrow.startsBefore)
        assertEquals(LocalTime.of(22, 0), intoTomorrow.start)
        assertNull(intoTomorrow.end)
    }

    @Test fun `tasks carry their account, id and XP`() {
        val row = build(todayTasks = listOf(task("leite")), taskXp = mapOf("leite" to 10)).rows.single() as WidgetRow.Task
        assertEquals("demo", row.accountId)
        assertEquals("leite", row.localId)
        assertEquals(10, row.xp)
        assertNull(build(todayTasks = listOf(task("pao"))).rows.single().let { (it as WidgetRow.Task).xp })
    }

    @Test fun `habits count only the ones active today`() {
        val habits = listOf(
            HabitEntity(1, "Ler", day.minusDays(5), 0),
            HabitEntity(2, "Treinar", day, 1),
            HabitEntity(3, "Futuro", day.plusDays(1), 2),
        )
        val checks = listOf(HabitCheckEntity(1, day), HabitCheckEntity(2, day.minusDays(1)), HabitCheckEntity(3, day))
        val state = build(habits = habits, checks = checks)
        assertEquals(2, state.habitsTotal)
        assertEquals(1, state.habitsDone)
    }

    @Test fun `rows are capped and the rest is counted`() {
        val many = (1..25).map { task("t%02d".format(it)) }
        val state = build(todayTasks = many)
        assertEquals(TodayWidgetPlanner.MAX_ROWS, state.rows.size)
        assertEquals(5, state.hiddenRows)
    }

    @Test fun `habits tab lists today's habits with done state and the month average`() {
        val habits = listOf(
            HabitEntity(1, "Ler", day.minusDays(1), 0),
            HabitEntity(2, "Treinar", day.minusDays(1), 1),
            HabitEntity(3, "Futuro", day.plusDays(1), 2),
        )
        // Yesterday 2 of 2 (100%), today 1 of 2 (50%): average 75%.
        val checks = listOf(HabitCheckEntity(1, day.minusDays(1)), HabitCheckEntity(2, day.minusDays(1)), HabitCheckEntity(2, day))
        val state = build(habits = habits, checks = checks)
        assertEquals(listOf(WidgetHabit(1, "Ler", false), WidgetHabit(2, "Treinar", true)), state.habits)
        assertEquals(75, state.monthAverage)
    }

    @Test fun `only the rows that fit are shown, with room for the more line`() {
        // 200 dp at 44 dp a row fits 4; 5 rows don't fit, so the "+N" line (30 dp) leaves room for 3.
        assertEquals(4, TodayWidgetPlanner.visibleRows(4, 200f, 44f, 30f))
        assertEquals(3, TodayWidgetPlanner.visibleRows(5, 200f, 44f, 30f))
        assertEquals(2, TodayWidgetPlanner.visibleRows(2, 200f, 44f, 30f))
        assertEquals(0, TodayWidgetPlanner.visibleRows(0, 200f, 44f, 30f))
        // Too small for any row: only the "+N" line.
        assertEquals(0, TodayWidgetPlanner.visibleRows(3, 20f, 44f, 30f))
    }

    @Test fun `no habits means no average`() {
        val state = build()
        assertTrue(state.habits.isEmpty())
        assertNull(state.monthAverage)
    }
}
