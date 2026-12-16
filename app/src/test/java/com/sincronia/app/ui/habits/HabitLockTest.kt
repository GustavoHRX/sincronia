package com.sincronia.app.ui.habits

import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sprint 7 (answer 3): the day is the deadline, plus one day to mark what was forgotten. */
class HabitLockTest {
    private val today = LocalDate.of(2026, 12, 12)

    @Test fun `today and yesterday can be marked`() {
        assertTrue(HabitLock.canEdit(today, today))
        assertTrue(HabitLock.canEdit(today.minusDays(1), today))
        assertTrue(HabitLock.isYesterday(today.minusDays(1), today))
        assertFalse(HabitLock.isLocked(today.minusDays(1), today))
    }

    @Test fun `the day before yesterday is locked, and the future never opens`() {
        assertFalse(HabitLock.canEdit(today.minusDays(2), today))
        assertTrue(HabitLock.isLocked(today.minusDays(2), today))
        assertFalse(HabitLock.canEdit(today.plusDays(1), today))
        assertFalse(HabitLock.isLocked(today.plusDays(1), today))
    }

    // After midnight, what was "today" becomes yesterday (still open) and "yesterday" closes.
    @Test fun `midnight moves the window by one day`() {
        val day = LocalDate.of(2026, 12, 11)
        assertTrue(HabitLock.canEdit(day, today))
        assertFalse(HabitLock.canEdit(day, today.plusDays(1)))
        // Day 1 of a month: the last day of the month before is still yesterday.
        assertTrue(HabitLock.canEdit(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 1)))
    }
}
