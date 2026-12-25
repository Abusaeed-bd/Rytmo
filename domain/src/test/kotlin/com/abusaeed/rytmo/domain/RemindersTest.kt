package com.abusaeed.rytmo.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemindersTest {
    @Test
    fun bedtimeCountsBackFromWakingAcrossMidnight() {
        assertEquals(23 * 60, Reminders.bedtime(7 * 60, 480, 0))
        assertEquals(22 * 60 + 30, Reminders.bedtime(7 * 60, 480, 30))
        assertEquals(60, Reminders.bedtime(9 * 60, 480, 0))
    }

    @Test
    fun bedReminderWindow() {
        val bed = 23 * 60
        assertFalse(Reminders.bedDue(22 * 60, bed))
        assertTrue(Reminders.bedDue(22 * 60 + 15, bed))
        assertTrue(Reminders.bedDue(23 * 60 + 30, bed))
        assertFalse(Reminders.bedDue(23 * 60 + 40, bed))
        // Bedtime just after midnight is announced the evening before.
        assertTrue(Reminders.bedDue(23 * 60 + 50, 20))
        assertTrue(Reminders.bedDue(10, 23 * 60 + 50))
    }

    @Test
    fun morningOnly() {
        assertFalse(Reminders.morningDue(3 * 60))
        assertTrue(Reminders.morningDue(8 * 60))
        assertFalse(Reminders.morningDue(13 * 60))
    }
}
