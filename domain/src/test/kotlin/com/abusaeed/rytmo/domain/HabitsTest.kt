package com.abusaeed.rytmo.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitsTest {
    private val start = LocalDate.of(2026, 1, 1)

    @Test
    fun comparesTheFollowingNight() {
        val journal = (0L..9L).associate { start.plusDays(it) to setOf(if (it % 2 == 0L) "caffeine" else Habits.NONE) }
        val days = (1L..10L).map { DaySummary(start.plusDays(it), hrvMs = if (it % 2 == 1L) 40.0 else 50.0) }
        val effect = Habits.effects(journal, days).single()
        assertEquals("caffeine", effect.tag)
        assertEquals(40.0, effect.with, 0.001)
        assertEquals(50.0, effect.without, 0.001)
    }

    @Test
    fun saysNothingFromTooFewDays() {
        val journal = (0L..2L).associate { start.plusDays(it) to setOf("nap") }
        val days = (1L..3L).map { DaySummary(start.plusDays(it), hrvMs = 40.0) }
        assertTrue(Habits.effects(journal, days).isEmpty())
    }

    @Test
    fun cycleUsesRecordedGaps() {
        val today = start.plusDays(70)
        val estimate = Cycle.estimate(listOf(start, start.plusDays(30), start.plusDays(60)), today)!!
        assertEquals(30, estimate.usualLength)
        assertEquals(11, estimate.dayOfCycle)
        assertEquals(start.plusDays(90), estimate.nextStart)
        assertNull(Cycle.estimate(emptyList(), today))
    }
}
