package com.abusaeed.rytmo.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FitnessTest {
    private val today = LocalDate.of(2026, 12, 26)

    @Test
    fun theEstimateNeedsAgeAndAWeek() {
        val days = (0L until 7).map { DaySummary(today.minusDays(it), sleepHr = 60.0) }
        assertEquals(15.3 * (208 - 0.7 * 30) / 60, Fitness.estimate(today, days, 30)!!, 1e-9)
        assertNull(Fitness.estimate(today, days, 0))
        assertNull(Fitness.estimate(today, days.take(6), 30))
    }

    @Test
    fun aBreathGoesThroughItsParts() {
        assertEquals(Moment(Breath.IN, 0f, 4), Breathing.at(Pattern4.SLOW, 0))
        assertEquals(Moment(Breath.OUT, 1f, 6), Breathing.at(Pattern4.SLOW, 4000))
        assertEquals(Moment(Breath.OUT, 0.5f, 3), Breathing.at(Pattern4.SLOW, 7000))
        assertEquals(Breath.IN, Breathing.at(Pattern4.SLOW, 10_000).breath)
        assertEquals(Breath.HOLD_EMPTY, Breathing.at(Pattern4.BOX, 13_000).breath)
    }
}
