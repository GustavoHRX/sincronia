package com.sincronia.app.ui.habits

import com.sincronia.app.core.database.HabitCheckEntity
import com.sincronia.app.core.database.HabitEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HabitProgressTest {
    private val day = LocalDate.of(2026, 12, 10)
    private fun habit(id: Long, createdOn: LocalDate = day.minusDays(30)) = HabitEntity(id, "H$id", createdOn, id.toInt())

    @Test fun `one habit done fills the whole day`() {
        assertEquals(1f, HabitProgress.fraction(day, listOf(habit(1)), listOf(HabitCheckEntity(1, day)))!!, 0f)
    }

    @Test fun `two habits and one done fill half`() {
        assertEquals(0.5f, HabitProgress.fraction(day, listOf(habit(1), habit(2)), listOf(HabitCheckEntity(2, day)))!!, 0f)
    }

    @Test fun `each habit is an equal share`() {
        val habits = (1L..3L).map { habit(it) }
        assertEquals(0f, HabitProgress.fraction(day, habits, emptyList())!!, 0f)
        assertEquals(2f / 3f, HabitProgress.fraction(day, habits, listOf(HabitCheckEntity(1, day), HabitCheckEntity(3, day)))!!, 0.0001f)
        assertEquals(0.25f, HabitProgress.fraction(day, (1L..4L).map { habit(it) }, listOf(HabitCheckEntity(4, day)))!!, 0f)
    }

    @Test fun `checks of other days or of deleted habits do not count`() {
        val checks = listOf(HabitCheckEntity(1, day.minusDays(1)), HabitCheckEntity(99, day))
        assertEquals(0f, HabitProgress.fraction(day, listOf(habit(1)), checks)!!, 0f)
    }

    @Test fun `a habit created later does not count in the days before it`() {
        val habits = listOf(habit(1), habit(2, createdOn = day))
        // Yesterday only habit 1 existed: done means the whole day.
        assertEquals(1f, HabitProgress.fraction(day.minusDays(1), habits, listOf(HabitCheckEntity(1, day.minusDays(1))))!!, 0f)
        // Today both count.
        assertEquals(0.5f, HabitProgress.fraction(day, habits, listOf(HabitCheckEntity(1, day)))!!, 0f)
    }

    @Test fun `no habit means an empty day`() {
        assertNull(HabitProgress.fraction(day, emptyList(), emptyList()))
        assertNull(HabitProgress.fraction(day.minusDays(1), listOf(habit(1, createdOn = day)), emptyList()))
    }

    @Test fun `month average counts only days up to today`() {
        val month = YearMonth.of(2026, 12)
        val habits = listOf(habit(1, createdOn = LocalDate.of(2026, 12, 1)))
        val checks = listOf(HabitCheckEntity(1, LocalDate.of(2026, 12, 1)), HabitCheckEntity(1, LocalDate.of(2026, 12, 2)))
        // 2 of the first 4 days done; the rest of December has not happened yet.
        assertEquals(0.5f, HabitProgress.monthAverage(month, LocalDate.of(2026, 12, 4), habits, checks)!!, 0f)
        assertNull(HabitProgress.monthAverage(YearMonth.of(2027, 1), LocalDate.of(2026, 12, 4), habits, checks))
    }

    @Test fun `the month grid has one column per week starting on Sunday`() {
        val columns = HabitProgress.monthColumns(YearMonth.of(2026, 12))
        // 1 December 2026 is a Tuesday: the first column starts on Sunday 29 November, outside the month.
        assertEquals(5, columns.size)
        assertNull(columns[0][0])
        assertNull(columns[0][1])
        assertEquals(LocalDate.of(2026, 12, 1), columns[0][2])
        assertEquals(DayOfWeek.SUNDAY, columns[1][0]!!.dayOfWeek)
        assertEquals(LocalDate.of(2026, 12, 31), columns[4][4])
        assertNull(columns[4][5])
        assertEquals(31, columns.flatten().count { it != null })
    }

    @Test fun `with four habits each one done is one shade darker`() {
        assertEquals(listOf(0, 1, 2, 3, 4), listOf(0f, 0.25f, 0.5f, 0.75f, 1f).map { HabitProgress.level(it) })
    }

    @Test fun `no habit counting is the gray shade`() {
        assertEquals(0, HabitProgress.level(null))
    }

    @Test fun `only a full day reaches the darkest shade`() {
        assertEquals(1, HabitProgress.level(1f / 3))
        assertEquals(2, HabitProgress.level(2f / 3))
        assertEquals(3, HabitProgress.level(0.99f))
        assertEquals(2, HabitProgress.level(0.5f))
    }
}
