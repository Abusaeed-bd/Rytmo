package com.abusaeed.rytmo.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** All values here are made up. */
class DataCheckTest {
    private val zone = ZoneId.of("Asia/Dhaka")

    private fun sample(time: String, value: Double, source: String) =
        Sample(LocalDateTime.parse(time).atZone(zone).toInstant(), value, source)

    @Test
    fun sourcesAreReportedSeparately() {
        val steps = listOf(
            sample("2026-12-24T10:00", 500.0, "b"),
            sample("2026-12-24T09:00", 1000.0, "a"),
            sample("2026-12-24T11:00", 200.0, "a"),
        )
        val stats = DataCheck.bySource(steps)
        assertEquals(listOf("a", "b"), stats.map { it.source })
        assertEquals(1200.0, stats[0].total, 0.0)
    }

    @Test
    fun reportShowsReadingsMissingAndNotAllowed() {
        val day = DayData(
            date = LocalDate.of(2026, 12, 24),
            readings = mapOf(DataType.HRV to listOf(sample("2026-12-24T04:49", 35.0, Sources.KSTYLE))),
            sleep = emptyList(),
            notAllowed = setOf(DataType.DISTANCE),
            sleepAllowed = true,
        )
        val text = DataCheck.report(day, zone)
        assertTrue(text.contains("04:49=35"))
        assertTrue(text.contains("== DISTANCE (m)\nnot allowed"))
        assertTrue(text.contains("== STEPS (steps)\nno data"))
        assertTrue(text.contains("== SLEEP\nno data"))
    }
}
