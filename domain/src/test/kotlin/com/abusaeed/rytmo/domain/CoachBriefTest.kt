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
}
