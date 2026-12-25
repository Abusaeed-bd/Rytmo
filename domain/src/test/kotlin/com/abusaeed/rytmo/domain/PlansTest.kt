package com.abusaeed.rytmo.domain

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlansTest {
    private val today = LocalDate.of(2026, 3, 30)
    private val zone = ZoneOffset.UTC

    private fun night(date: LocalDate, hrv: Double = 50.0, heart: Double = 55.0, asleep: Int = 480, load: Double = 8.0) =
        DaySummary(date, asleepMin = asleep, hrvMs = hrv, sleepHr = heart, load = load)

    private fun history(count: Int) = (0 until count).map { night(today.minusDays(it.toLong())) }

    private fun session(fromHour: Int, fromMinute: Int, minutes: Long): SleepSession {
        val start = today.atTime(fromHour, fromMinute).toInstant(zone)
        return SleepSession(start, start.plusSeconds(minutes * 60), emptyList(), "band")
    }

    @Test
    fun anOrdinaryDayNeedsTheUsualSleep() {
        val plan = SleepPlan.forNight(today, history(10), 480, emptyList(), zone)
        assertEquals(480, plan.total)
    }

    @Test
    fun loadAddsAndANapTakesAway() {
        val days = history(10).map { if (it.date == today) it.copy(load = 14.0) else it }
        val plan = SleepPlan.forNight(today, days, 480, listOf(session(14, 0, 30)), zone)
        assertEquals(24, plan.load)
        assertEquals(30, plan.nap)
        assertEquals(474, plan.total)
    }

    @Test
    fun onlyAfternoonSleepIsANap() {
        val sleep = listOf(session(2, 0, 300), session(13, 0, 40), session(19, 0, 50))
        assertEquals(40, SleepPlan.napMinutes(today, sleep, zone))
        assertEquals(420, SleepPlan(480, 0, 0, 90).total)
    }

    @Test
    fun loadTargetFollowsRecoveryAndUsualLoad() {
        assertNull(LoadTarget.daily(today, history(5), 480))
        val early = LoadTarget.daily(today, history(10), 480)!!
        assertEquals(6.4, early.low, 0.001)
        assertEquals(8.8, early.high, 0.001)
        val scored = LoadTarget.daily(today, history(20), 480)!!
        assertTrue(scored.fromRecovery)
        val tired = history(20).map { if (it.date == today) it.copy(hrvMs = 20.0, sleepHr = 75.0, asleepMin = 120) else it }
        assertTrue(LoadTarget.daily(today, tired, 480)!!.high < scored.high)
        // A very quiet person still gets a target above nothing.
        val quiet = history(10).map { it.copy(load = 0.0) }
        assertEquals(3.2, LoadTarget.daily(today, quiet, 480)!!.low, 0.001)
    }

    @Test
    fun resilienceWaitsForNightsThenJudgesThem() {
        val early = ResilienceScore.compute(today, history(12), 480, zone)
        assertEquals(ResilienceResult.Learning(5, 10), early)
        val good = ResilienceScore.compute(today, history(30), 480, zone) as ResilienceResult.Ready
        assertEquals(Resilience.STRONG, good.level)
        assertEquals(100, good.score)
        val hard = history(30).map {
            if (it.date.isAfter(today.minusDays(7))) it.copy(hrvMs = 25.0, sleepHr = 70.0, asleepMin = 240) else it
        }
        val result = ResilienceScore.compute(today, hard, 480, zone) as ResilienceResult.Ready
        assertTrue(result.score < good.score)
    }
}
