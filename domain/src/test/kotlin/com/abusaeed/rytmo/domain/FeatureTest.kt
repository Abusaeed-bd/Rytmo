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
        // Hours of sitting and light movement earn nothing.
        assertEquals(0.0, Load.compute((0..300).map { hr(it, 95) }, max, 69.0)!!.load, 0.001)
        val hour = Load.compute((0..60).map { hr(it, 140) }, max, 60.0)!!
        assertEquals(61, hour.zoneMinutes[2])
        assertTrue(hour.load > 9 && hour.load < 13)
        assertTrue(Load.compute((0..1000).map { hr(it, 180) }, max, 60.0)!!.load <= Load.SCALE)
        assertNull(Load.maxHeartRate(0))
    }

    @Test
    fun raisedHeartRateNeedsTenMinutes() {
        val max = Load.maxHeartRate(30)!!
        assertTrue(Load.activePeriods((0..8).map { hr(it, 130) }, max, 60.0).isEmpty())
        assertEquals(1, Load.activePeriods((0..12).map { hr(it, 130) }, max, 60.0).size)
        assertEquals(2, Load.activePeriods((0..12).map { hr(it, 130) } + (40..55).map { hr(it, 130) }, max, 60.0).size)
    }

    @Test
    fun restingHeartRateIsLastNightElseTheUsualOne() {
        val days = listOf(
            DaySummary(today.minusDays(2), sleepHr = 60.0),
            DaySummary(today.minusDays(1), sleepHr = 70.0),
            DaySummary(today, sleepHr = 66.0),
        )
        assertEquals(66.0, Load.restingHeartRate(days, today)!!, 0.0)
        assertEquals(66.0, Load.restingHeartRate(days, today.plusDays(1))!!, 0.0)
        assertNull(Load.restingHeartRate(emptyList(), today))
    }

    @Test
    fun catchUpIsZeroWhenSleptEnough() {
        assertEquals(0, SleepAnalysis.catchUp(today, listOf(DaySummary(today, asleepMin = 470)), 480))
        assertEquals(35, SleepAnalysis.catchUp(today, listOf(DaySummary(today, asleepMin = 340)), 480))
    }

    @Test
    fun unitsConvertBothWaysAndAgeCountsBirthdays() {
        assertEquals(5 to 7, Units.feetInches(Units.centimetres(5, 7)))
        assertEquals(70.0, Units.kilograms(Units.weight(70.0, WeightUnit.LB), WeightUnit.LB), 0.001)
        assertEquals(1.0, Units.distance(1609.344, DistanceUnit.MILES), 0.001)
        assertEquals(418.4, Units.energy(100.0, EnergyUnit.KJ), 0.001)
        assertEquals(29, Units.age(LocalDate.of(1996, 12, 25), LocalDate.of(2026, 12, 24)))
        assertEquals(30, Units.age(LocalDate.of(1996, 12, 24), LocalDate.of(2026, 12, 24)))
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
