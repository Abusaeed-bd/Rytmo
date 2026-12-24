package com.abusaeed.rytmo.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachTest {
    private val today = LocalDate.of(2026, 2, 1)

    private fun history(todayHr: Double, todayHrv: Double, asleep: Int = 480) =
        (1L..20L).map { DaySummary(today.minusDays(it), asleepMin = 480, hrvMs = 49.0 + it % 2, sleepHr = 59.0 + it % 2) } +
            DaySummary(today, asleepMin = asleep, hrvMs = todayHrv, sleepHr = todayHr)

    @Test
    fun badNightAsksWhyAndAdvisesRest() {
        val days = history(75.0, 30.0, asleep = 300)
        assertTrue(Coach.question(today, days, emptyMap())!!.because)
        val kinds = Coach.advise(today, days, 480, emptyMap()).map { it.kind }
        assertEquals(listOf(AdviceKind.SIGNALS_OFF, AdviceKind.REST_DAY, AdviceKind.EARLIER_BED), kinds)
    }

    @Test
    fun answeredDayIsNotAskedAgain() {
        val journal = mapOf(today.minusDays(1) to setOf(Habits.NONE))
        assertNull(Coach.question(today, history(60.0, 50.0), journal))
    }

    @Test
    fun adviceRatedUnhelpfulStopsButSafetyAdviceStays() {
        val days = history(75.0, 30.0)
        val ratings = AdviceKind.entries.associateWith { Rating(0, 5) }
        val kinds = Coach.advise(today, days, 480, emptyMap(), ratings).map { it.kind }
        assertTrue(AdviceKind.SIGNALS_OFF in kinds)
        assertFalse(AdviceKind.REST_DAY in kinds)
    }
}
