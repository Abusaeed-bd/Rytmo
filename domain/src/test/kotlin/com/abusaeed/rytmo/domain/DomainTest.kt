package com.abusaeed.rytmo.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** All values here are made up. No real health data belongs in this repository. */
class DomainTest {
    private val zone = ZoneId.of("Asia/Dhaka")
    private val today = LocalDate.of(2026, 12, 24)

    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant()

    private fun sample(time: String, value: Double, source: String = Sources.KSTYLE) =
        Sample(at(time), value, source)

    private fun history(n: Int): List<DaySummary> {
        // Mean 50 / sd 5 for HRV and mean 60 / sd 3 for sleeping HR when n = 14.
        val k = sqrt(13.0 / 14.0)
        return (1..n).map { i ->
            val sign = if (i % 2 == 0) 1 else -1
            DaySummary(today.minusDays(i.toLong()), hrvMs = 50 + sign * 5 * k, sleepHr = 60 + sign * 3 * k)
        }
    }

    @Test
    fun scoreMatchesTheDocumentedFormula() {
        val days = history(14) + DaySummary(today, asleepMin = 428, hrvMs = 54.0, sleepHr = 58.0)
        val result = RecoveryScore.compute(today, days) as Recovery.Ready
        assertEquals(70, result.hrvPart)
        assertEquals(67, result.sleepHrPart)
        assertEquals(89, result.sleepPart)
        assertEquals(75, result.score)
        assertEquals(Band.GOOD, result.band)
    }

    @Test
    fun tooFewNightsMeansCalibrating() {
        val result = RecoveryScore.compute(today, history(5))
        assertEquals(Recovery.Calibrating(5, 14), result)
    }

    @Test
    fun missingInputGivesNoScore() {
        val days = history(14) + DaySummary(today, asleepMin = 400, sleepHr = 58.0)
        assertEquals(Recovery.Missing(setOf(Input.HRV)), RecoveryScore.compute(today, days))
    }

    @Test
    fun sleepCountsAsleepAndAwakeSeparatelyAndOverlapOnce() {
        val session = SleepSession(
            at("2026-12-23T23:00"), at("2026-12-24T06:00"),
            listOf(
                StageSpan(at("2026-12-23T23:00"), at("2026-12-24T02:00"), StageType.LIGHT),
                StageSpan(at("2026-12-24T02:00"), at("2026-12-24T02:30"), StageType.AWAKE),
                StageSpan(at("2026-12-24T02:30"), at("2026-12-24T04:00"), StageType.DEEP),
                StageSpan(at("2026-12-24T04:00"), at("2026-12-24T06:00"), StageType.REM),
            ),
            Sources.KSTYLE,
        )
        // The same night written twice, plus the same night from another app.
        val raw = RawData(sleep = listOf(session, session, session.copy(source = Sources.GOOGLE_FIT)))
        val day = Summarizer.summarize(raw, zone, today, today).single()
        assertEquals(420, day.inBedMin)
        assertEquals(390, day.asleepMin)
        assertEquals(30, day.awakeMin)
        assertEquals(90, day.deepMin)
        assertEquals(120, day.remMin)
        assertEquals(180, day.lightMin)
        assertEquals(Sources.KSTYLE, day.sleepSource)
    }

    @Test
    fun sessionWithoutStagesKeepsStagesUnknown() {
        val raw = RawData(
            sleep = listOf(SleepSession(at("2026-12-23T23:30"), at("2026-12-24T05:30"), emptyList(), "other")),
        )
        val day = Summarizer.summarize(raw, zone, today, today).single()
        assertEquals(360, day.asleepMin)
        assertNull(day.deepMin)
        assertNull(day.awakeMin)
    }

    @Test
    fun stepsAreNeverAddedAcrossApps() {
        val raw = RawData(
            steps = listOf(
                sample("2026-12-24T09:00", 1000.0),
                sample("2026-12-24T10:00", 500.0),
                sample("2026-12-24T09:00", 4000.0, "android"),
                sample("2026-12-24T09:00", 3000.0, Sources.GOOGLE_FIT),
            ),
        )
        assertEquals(1500L, Summarizer.summarize(raw, zone, today, today).single().steps)
    }

    @Test
    fun hrvUsesOnlyReadingsDuringSleep() {
        val raw = RawData(
            hrv = listOf(sample("2026-12-24T01:00", 40.0), sample("2026-12-24T02:00", 50.0), sample("2026-12-24T14:00", 99.0)),
            sleep = listOf(SleepSession(at("2026-12-23T23:00"), at("2026-12-24T06:00"), emptyList(), Sources.KSTYLE)),
        )
        assertEquals(45.0, Summarizer.summarize(raw, zone, today, today).single().hrvMs!!, 0.001)
    }

    @Test
    fun dayWithoutDataIsNotCreated() {
        assertTrue(Summarizer.summarize(RawData(), zone, today.minusDays(3), today).isEmpty())
    }

    @Test
    fun sleepingHeartRateIgnoresDaytimeReadings() {
        val night = (0 until 30).map { sample("2026-12-24T01:%02d".format(it), if (it < 15) 60.0 else 64.0) }
        val daytime = (0 until 50).map { sample("2026-12-24T14:%02d".format(it), 100.0) }
        val raw = RawData(
            heartRate = night + daytime,
            sleep = listOf(SleepSession(at("2026-12-23T23:00"), at("2026-12-24T06:00"), emptyList(), Sources.KSTYLE)),
        )
        assertEquals(62.0, Summarizer.summarize(raw, zone, today, today).single().sleepHr!!, 0.001)
    }

    @Test
    fun aFewReadingsAreNotEnoughForSleepingHeartRate() {
        val raw = RawData(
            heartRate = (0 until 5).map { sample("2026-12-24T01:0$it", 60.0) },
            sleep = listOf(SleepSession(at("2026-12-23T23:00"), at("2026-12-24T06:00"), emptyList(), Sources.KSTYLE)),
        )
        assertNull(Summarizer.summarize(raw, zone, today, today).single().sleepHr)
    }
}
