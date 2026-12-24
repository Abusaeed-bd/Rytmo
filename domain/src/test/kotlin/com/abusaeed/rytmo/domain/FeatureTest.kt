package com.abusaeed.rytmo.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureTest {
    private val zone = ZoneId.of("Asia/Dhaka")
    private val today = LocalDate.of(2026, 1, 20)
    private fun at(text: String): Instant = java.time.LocalDateTime.parse(text).atZone(zone).toInstant()
    private fun hr(minute: Int, bpm: Int) =
        Sample(at("2026-01-20T10:00").plusSeconds(minute * 60L), bpm.toDouble(), "a")

    @Test
    fun loadGrowsWithTimeInZonesAndStaysBelowTheScale() {
        val max = Load.maxHeartRate(30)!!
        assertEquals(187.0, max, 0.001)
        assertEquals(0.0, Load.compute(listOf(hr(0, 70), hr(3, 70)), max)!!.load, 0.001)
        val hour = Load.compute((0..60).map { hr(it, 140) }, max)!!
        assertEquals(61, hour.zoneMinutes[2])
        assertTrue(hour.load > 9 && hour.load < 16)
        assertTrue(Load.compute((0..1000).map { hr(it, 180) }, max)!!.load <= Load.SCALE)
        assertNull(Load.maxHeartRate(0))
    }

    @Test
    fun activePeriodNeedsTenMinutes() {
        val max = 187.0
        assertTrue(Load.activePeriods((0..8).map { hr(it, 130) }, max).isEmpty())
        assertEquals(1, Load.activePeriods((0..12).map { hr(it, 130) }, max).size)
        assertEquals(2, Load.activePeriods((0..12).map { hr(it, 130) } + (40..55).map { hr(it, 130) }, max).size)
    }

    @Test
    fun sleepScoreUsesDurationStagesAndContinuity() {
        val day = DaySummary(today, asleepMin = 360, inBedMin = 360, deepMin = 60, remMin = 30)
        val score = SleepAnalysis.score(day, 480)!!
        assertEquals(75, score.duration)
        assertEquals(50, score.restorative)
        assertEquals(73, score.score)
        assertNull(SleepAnalysis.score(DaySummary(today), 480))
    }

    @Test
    fun sameBedtimeEveryNightIsFullyConsistent() {
        val days = (0L..5L).map {
            val date = today.minusDays(it)
            DaySummary(date, asleepMin = 420, bedTime = at("${date.minusDays(1)}T23:50"), wakeTime = at("${date}T07:00"))
        }
        assertEquals(100, SleepAnalysis.consistency(today, days, zone))
        assertEquals(360 to 6, SleepAnalysis.debt(today, days, 480))
    }

    @Test
    fun monitorComparesWithOwnRange() {
        val history = (1L..10L).map { DaySummary(today.minusDays(it), sleepHr = 60.0 + it % 2) }
        fun check(value: Double?) = HealthMonitor.check(today, history + DaySummary(today, sleepHr = value), 2.0) { it.sleepHr }
        assertEquals(VitalStatus.ABOVE, check(70.0).status)
        assertEquals(VitalStatus.IN_RANGE, check(61.0).status)
        assertEquals(VitalStatus.MISSING, check(null).status)
        val short = HealthMonitor.check(today, history.take(3) + DaySummary(today, sleepHr = 61.0), 2.0) { it.sleepHr }
        assertEquals(VitalStatus.LEARNING, short.status)
    }

    @Test
    fun savedReadingsSurviveEncodingAndMerging() {
        val day = DayRaw(
            heartRate = listOf(hr(0, 70)),
            sleep = listOf(
                SleepSession(at("2026-01-19T23:00"), at("2026-01-20T06:00"),
                    listOf(StageSpan(at("2026-01-19T23:00"), at("2026-01-20T06:00"), StageType.DEEP)), "a"),
            ),
        )
        assertEquals(day, RawCodec.decode(RawCodec.encode(day)))
        val merged = day.plus(DayRaw(heartRate = listOf(hr(1, 72))))
        assertEquals(2, merged.heartRate.size)
        assertEquals(1, merged.sleep.size)
    }

    @Test
    fun missingNewValuesDoNotEraseSavedOnes() {
        val saved = DaySummary(today, asleepMin = 400, hrvMs = 45.0, steps = 100, load = 3.0)
        val merged = DaySummary(today, steps = 900).keeping(saved)
        assertEquals(400, merged.asleepMin)
        assertEquals(45.0, merged.hrvMs!!, 0.0)
        assertEquals(900L, merged.steps)
        assertEquals(3.0, merged.load!!, 0.0)
    }

    @Test
    fun energyOnlyDrains() {
        val points = DayDetail.energy(60, 60.0, at("2026-01-20T09:00"), (0..120 step 5).map { hr(it, 100) })
        assertEquals(60, points.first().second)
        assertTrue(points.last().second < 60)
    }
}
