package com.abusaeed.rytmo.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyAndWhyTest {
    private val today = LocalDate.of(2026, 12, 26)

    private fun usual(count: Int) = (1..count).map {
        DaySummary(today.minusDays(it.toLong()), asleepMin = 480, hrvMs = 50.0, sleepHr = 60.0)
    }

    @Test
    fun reasonsAddUpAndNameTheBiggestLoss() {
        val days = usual(20) + DaySummary(today, asleepMin = 360, hrvMs = 50.0, sleepHr = 60.0)
        val why = Why.recovery(today, days, 480)!!
        assertEquals(listOf(20, 15, 23), why.points.map { it.got })
        assertEquals(Input.HRV, why.biggest)
        assertEquals(65, why.withFullSleep)
        // Yesterday was a usual night with full sleep: 65. Today 58.
        assertEquals(-7, why.sinceYesterday)
        assertEquals(Input.SLEEP, why.movedBy)
    }

    @Test
    fun noReasonWithoutAScore() {
        assertNull(Why.recovery(today, usual(5), 480))
    }

    @Test
    fun confidenceFollowsWhatItRestsOn() {
        assertEquals(Confidence.LOW, Why.confidence(28, 2))
        assertEquals(Confidence.FAIR, Why.confidence(15, 9))
        assertEquals(Confidence.GOOD, Why.confidence(28, null))
    }

    @Test
    fun hrvTrendNeedsEnoughOfBothStretches() {
        val days = (0..34).map { DaySummary(today.minusDays(it.toLong()), hrvMs = if (it < 7) 42.0 else 50.0) }
        assertEquals(Trend.LOWER, Why.hrvTrend(today, days)!!.trend)
        assertNull(Why.hrvTrend(today, days.take(10)))
    }

    @Test
    fun agreementWaitsForDaysAndBothKinds() {
        val days = usual(40) + DaySummary(today, asleepMin = 480, hrvMs = 50.0, sleepHr = 60.0)
        val few = Feel.agreement(mapOf(today to 5), days, 480)
        assertNull(few.verdict)
        assertEquals(1, few.days)
        val allGood = (0..15).associate { today.minusDays(it.toLong()) to 4 }
        assertEquals(Feel.Verdict.NEEDS_BOTH, Feel.agreement(allGood, days, 480).verdict)
    }

    @Test
    fun agreementComparesGoodDaysWithTiredOnes() {
        val base = usual(60).map { if (it.date > today.minusDays(5)) it.copy(asleepMin = 200) else it }
        val days = base + DaySummary(today, asleepMin = 200, hrvMs = 50.0, sleepHr = 60.0)
        val ratings = (0..15).associate { today.minusDays(it.toLong()) to if (it < 5) 1 else 5 }
        assertEquals(Feel.Verdict.AGREES, Feel.agreement(ratings, days, 480).verdict)
    }

    @Test
    fun bmiUsesAsianCutOffs() {
        assertEquals(BmiBand.LOWER_RISK, Body.band(Body.bmi(66.0, 170f)!!))
        assertEquals(BmiBand.RAISED_RISK, Body.band(Body.bmi(70.0, 170f)!!))
        assertEquals(BmiBand.HIGH_RISK, Body.band(Body.bmi(80.0, 170f)!!))
        assertEquals(BmiBand.UNDER, Body.band(Body.bmi(50.0, 170f)!!))
        assertNull(Body.bmi(70.0, 0f))
    }

    @Test
    fun aGoalBelowTheHealthyRangeIsRefused() {
        assertFalse(Body.goalAllowed(50.0, 170f))
        assertTrue(Body.goalAllowed(62.0, 170f))
        assertFalse(Body.goalAllowed(62.0, 0f))
    }

    @Test
    fun waistIsComparedWithHeight() {
        assertEquals(WaistBand.BELOW_HALF, Body.waistBand(Body.waistRatio(80.0, 170f)!!))
        assertEquals(WaistBand.HALF_OR_MORE, Body.waistBand(Body.waistRatio(90.0, 170f)!!))
        assertEquals(WaistBand.HIGH, Body.waistBand(Body.waistRatio(105.0, 170f)!!))
    }

    @Test
    fun weightLineMovesSlowlyAndKeepsOnePointADay() {
        val history = Body.history(listOf(today.minusDays(1) to 80.0, today to 90.0, today to 81.0))
        assertEquals(2, history.size)
        assertEquals(80.0, history[0].trend, 0.001)
        assertEquals(80.1, history[1].trend, 0.001)
        assertNull(Body.monthChange(history))
    }

    @Test
    fun restingEnergyIsForAdultsOnly() {
        assertEquals(1705, Body.restingKcal(75.0, 175.2f, 29, Sex.MALE))
        assertNull(Body.restingKcal(50.0, 160f, 15, Sex.FEMALE))
    }

    @Test
    fun weighReminderIsAtMostWeekly() {
        assertTrue(Reminders.weighDue(8 * 60, 100, 90, null))
        assertFalse(Reminders.weighDue(8 * 60, 100, 95, null))
        assertFalse(Reminders.weighDue(8 * 60, 100, 90, 99))
        assertFalse(Reminders.weighDue(15 * 60, 100, null, null))
    }

    @Test
    fun checkReportListsEachSourceApart() {
        val zone = ZoneId.of("Asia/Dhaka")
        val at = Instant.parse("2026-12-26T02:00:00Z")
        val raw = DayRaw(
            heartRate = listOf(Sample(at, 60.0, "band"), Sample(at, 62.0, Sources.KSTYLE)),
        )
        val text = Verify.report(
            mapOf(today to raw), listOf(Sample(at, 100.0, Sources.KSTYLE)), listOf(Sample(at, 90.0, "band")), today, zone,
        )
        assertTrue(text.contains("2026-12-26,heart,band,1,60,60,60"))
        assertTrue(text.contains("2026-12-26,heart,com.kieslect.fashion,1,62,62,62"))
        assertTrue(text.contains("2026-12-26,8,band,90"))
        assertTrue(text.contains("2026-12-26 08:00:00,heart,band,60"))
    }
}
