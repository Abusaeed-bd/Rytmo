package com.abusaeed.rytmo.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {
    private val zone = ZoneId.of("Asia/Dhaka")
    private val today = LocalDate.of(2026, 12, 25)

    private fun at(date: LocalDate, hour: Int, minute: Int = 0) =
        LocalDateTime.of(date.year, date.month, date.dayOfMonth, hour, minute).atZone(zone).toInstant()

    private fun night(back: Long, asleep: Int = 420, hrv: Double = 50.0, heart: Double = 60.0) =
        DaySummary(today.minusDays(back), asleepMin = asleep, hrvMs = hrv, sleepHr = heart)

    @Test
    fun comparisonNeedsEnoughDaysOnBothSides() {
        val days = (0L until 30).map { night(it, asleep = 450) } + (30L until 36).map { night(it, asleep = 400) }
        val sleep = Compare.windows(today, days, 30, 480).first { it.measure == Measure.ASLEEP }
        assertEquals(450.0, sleep.now!!, 1e-9)
        assertNull(sleep.before)
        assertEquals(6, sleep.beforeDays)
    }

    @Test
    fun stepsOfTodayAreLeftOutOfTheComparison() {
        val days = listOf(DaySummary(today, steps = 100_000)) +
            (1L..30).map { DaySummary(today.minusDays(it), steps = 5000) }
        val steps = Compare.windows(today, days, 30, 480).first { it.measure == Measure.STEPS }
        assertEquals(5000.0, steps.now!!, 1e-9)
    }

    @Test
    fun anHourOfStressNeedsFiveReadings() {
        val samples = (0 until 5).map { Sample(at(today, 9, it), 40.0, "b") } +
            (0 until 4).map { Sample(at(today, 10, it), 90.0, "b") }
        val day = StressMap.of(samples, zone, today, today).single()
        assertEquals(40.0, day.hours[9]!!, 1e-9)
        assertNull(day.hours[10])
        assertNull(StressMap.busiestHour(listOf(day)))
        assertEquals(9, StressMap.busiestHour(listOf(day, day, day)))
    }

    @Test
    fun anExperimentCountsOnlyTheNightsAfterKeptDays() {
        val start = today.minusDays(10)
        val plan = Experiment("caffeine", false, start, 7)
        // Days 0-4 kept, day 5 missed, day 6 not filled in.
        val journal = (0L..4).associate { start.plusDays(it) to setOf("none") } +
            (start.plusDays(5) to setOf("caffeine"))
        val days = (0L..13).map { DaySummary(start.minusDays(it), asleepMin = 400) } +
            (1L..7).map { DaySummary(start.plusDays(it), asleepMin = if (it <= 5) 460 else 100) }
        val result = Experiments.evaluate(plan, journal, days, today)
        assertEquals(5, result.kept)
        assertEquals(1, result.missed)
        assertTrue(result.finished)
        val sleep = result.metrics.first { it.metric == Metric.ASLEEP }
        assertEquals(400.0, sleep.before!!, 1e-9)
        assertEquals(460.0, sleep.during!!, 1e-9)
    }

    @Test
    fun aForecastUsesTheRecoveryFormula() {
        val days = (0L until 28).map { night(it) }
        val outlook = Forecasting.tomorrow(today, days, 480, listOf(360, 480))!!
        // HRV and heart rate at their usual give 50 each; sleep gives 75 or 100.
        assertEquals(58, outlook[0].likely)
        assertEquals(65, outlook[1].likely)
        assertEquals(outlook[0].likely, outlook[0].low)
        assertNull(Forecasting.tomorrow(today, days.take(5), 480, listOf(480)))
    }

    @Test
    fun theBodyClockCopesWithMidnight() {
        val days = (0L until 10).map {
            val date = today.minusDays(it)
            val bed = if (it % 2 == 0L) at(date.minusDays(1), 23, 50) else at(date, 0, 10)
            DaySummary(date, bedTime = bed, wakeTime = at(date, 7))
        }
        val clock = BodyClock.of(today, days, zone)!!
        assertEquals(0, clock.bed)
        assertEquals(7 * 60, clock.wake)
        assertEquals(10, clock.spread)
        assertNull(BodyClock.of(today, days.take(6), zone))
    }

    @Test
    fun usualRangesNeedTwoWeeks() {
        val days = (1L..14).map { night(it, asleep = 400 + it.toInt()) }
        val sleep = BodyModel.usual(today, days, 480).first { it.measure == Measure.ASLEEP }
        assertTrue(sleep.low in 403.0..406.0)
        assertTrue(sleep.high in 409.0..412.0)
        assertTrue(BodyModel.usual(today, days.take(13), 480).isEmpty())
    }
}
