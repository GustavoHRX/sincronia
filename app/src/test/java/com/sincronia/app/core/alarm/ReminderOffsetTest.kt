package com.sincronia.app.core.alarm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderOffsetTest {
    @Test fun `split picks the largest exact unit`() {
        assertEquals(Offset(1, OffsetUnit.DAYS), ReminderOffset.split(1440))
        assertEquals(Offset(2, OffsetUnit.HOURS), ReminderOffset.split(120))
        assertEquals(Offset(90, OffsetUnit.MINUTES), ReminderOffset.split(90))
        assertEquals(Offset(4, OffsetUnit.WEEKS), ReminderOffset.split(40320))
        assertEquals(Offset(0, OffsetUnit.MINUTES), ReminderOffset.split(0))
    }

    @Test fun `parse respects the 4 week limit of Google`() {
        assertEquals(40320, ReminderOffset.parse("4", OffsetUnit.WEEKS))
        assertEquals(1440, ReminderOffset.parse(" 1 ", OffsetUnit.DAYS))
        assertNull(ReminderOffset.parse("29", OffsetUnit.DAYS))
        assertNull(ReminderOffset.parse("40321", OffsetUnit.MINUTES))
        assertNull(ReminderOffset.parse("", OffsetUnit.HOURS))
        assertNull(ReminderOffset.parse("-1", OffsetUnit.HOURS))
        assertNull(ReminderOffset.parse("99999999999", OffsetUnit.WEEKS))
    }

    @Test fun `normalize removes repeats, sorts and keeps at most 5`() {
        assertEquals(listOf(10, 120, 1440), ReminderOffset.normalize(listOf(1440, 120, 10, 120)))
        assertEquals(listOf(1, 2, 3, 4, 5), ReminderOffset.normalize(listOf(6, 5, 4, 3, 2, 1)))
        assertEquals(listOf(0), ReminderOffset.normalize(listOf(0, 50000)))
    }

    @Test fun `limits`() {
        assertTrue(ReminderOffset.isValid(0))
        assertTrue(ReminderOffset.isValid(40320))
        assertFalse(ReminderOffset.isValid(40321))
    }
}
