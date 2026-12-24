package com.abusaeed.rytmo.data

import com.abusaeed.rytmo.domain.DaySummary
import com.abusaeed.rytmo.domain.Sample
import com.abusaeed.rytmo.domain.Sources
import com.abusaeed.rytmo.domain.Summarizer
import java.time.LocalDate
import java.time.ZoneId

data class SyncResult(val days: List<DaySummary>, val heartRateToday: List<Sample>)

class Repository(private val health: HealthSource, private val dao: DayDao) {

    suspend fun stored(): List<DaySummary> = dao.all().map { it.toDomain() }

    /** Re-reads the readable window and replaces those days in the local database. */
    suspend fun sync(granted: Set<String>): SyncResult {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        // Without the history permission only about 30 days can be read.
        val first = today.minusDays(if (health.hasHistory(granted)) 89L else 28L)
        val from = first.minusDays(1).atTime(18, 0).atZone(zone).toInstant()
        val now = java.time.Instant.now()

        val raw = health.read(granted, from, now)
        val days = Summarizer.summarize(raw, zone, first, today)
        dao.replaceFrom(first.toString(), days.map { it.toEntity() })

        val midnight = today.atStartOfDay(zone).toInstant()
        val heartRate = Sources.preferred(
            raw.heartRate.filter { !it.time.isBefore(midnight) && it.value in 25.0..250.0 },
        ).sortedBy { it.time }

        return SyncResult(stored(), heartRate)
    }
}
