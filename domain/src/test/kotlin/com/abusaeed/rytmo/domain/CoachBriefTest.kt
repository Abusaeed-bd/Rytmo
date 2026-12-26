package com.abusaeed.rytmo.domain

import java.time.LocalDate
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachBriefTest {
    private val today = LocalDate.of(2026, 3, 20)

    private fun day(back: Long, asleep: Int?, steps: Long?) = DaySummary(
        today.minusDays(back), asleep, null, null, null, null, null, null, null, null, null, null, steps,
        null, null, null, null,
    )

    @Test
    fun missingFiguresAreLeftOutAndOldDaysToo() {
        val text = CoachBrief.build(
            listOf(day(0, 440, null), day(1, null, null), day(30, 400, 9000)),
            today, 480, 8000, 0, mapOf(today to setOf("late_screen")),
        )
        assertTrue("2026-03-20 (today): slept 7h 20m, noted: late screen" in text)
        assertTrue("steps " !in text.substringAfter("newest first"))
        assertTrue("2026-03-19" !in text)
        assertTrue("2026-02-18" !in text)
        assertTrue("age" !in text.substringAfter("The person:").substringBefore('\n'))
    }

    @Test
    fun theWeekAndTodaysRecoveryAreWorkedOutForTheModel() {
        val days = (0L..20L).map {
            DaySummary(today.minusDays(it), asleepMin = if (it == 0L) 400 else 480, hrvMs = 50.0, sleepHr = if (it == 0L) 75.0 else 64.0)
        }
        val text = CoachBrief.build(days, today, 480, 8000, 40, emptyMap())
        assertTrue("shortest 6h 40m on 2026-03-20" in text)
        assertTrue("1 nights were under the need" in text)
        assertTrue("sleeping heart rate 75, higher than the usual 64 (scores 0 of 100)" in text)
        assertTrue("The weakest part is sleeping heart rate." in text)
    }
}
