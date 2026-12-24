package com.abusaeed.rytmo.data

import com.abusaeed.rytmo.domain.DayData
import com.abusaeed.rytmo.domain.DayRaw
import com.abusaeed.rytmo.domain.DaySummary
import com.abusaeed.rytmo.domain.Load
import com.abusaeed.rytmo.domain.RawCodec
import com.abusaeed.rytmo.domain.RawData
import com.abusaeed.rytmo.domain.Summarizer
import com.abusaeed.rytmo.domain.keeping
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SyncResult(val days: List<DaySummary>, val today: DayData)

class Repository(private val health: HealthSource, private val dao: DayDao, private val settings: Settings) {

    suspend fun stored(): List<DaySummary> = dao.all().map { it.toDomain() }

    suspend fun savedDay(date: LocalDate): DayRaw =
        dao.raw(date.toString())?.let { RawCodec.decode(it.data) } ?: DayRaw()

    /** Re-reads the readable window. Saved days are updated, never removed. */
    suspend fun sync(granted: Set<String>): SyncResult = withContext(Dispatchers.Default) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        // Without the history permission only about 30 days can be read.
        val first = today.minusDays(if (health.hasHistory(granted)) 89L else 28L)
        val from = first.minusDays(1).atTime(18, 0).atZone(zone).toInstant()

        val raw = health.read(granted, from, Instant.now())
        val saved = stored().associateBy { it.date }
        val days = Summarizer.summarize(raw, zone, first, today, Load.maxHeartRate(settings.age))
            .map { day -> saved[day.date]?.let { day.keeping(it) } ?: day }
        dao.insert(days.map { it.toEntity() })
        saveReadings(raw, zone, first)

        SyncResult(stored(), health.day(granted, today, zone))
    }

    private suspend fun saveReadings(raw: RawData, zone: ZoneId, first: LocalDate) {
        val heartRate = raw.heartRate.groupBy { it.time.atZone(zone).toLocalDate() }
        val hrv = raw.hrv.groupBy { it.time.atZone(zone).toLocalDate() }
        val spo2 = raw.spo2.groupBy { it.time.atZone(zone).toLocalDate() }
        val sleep = raw.sleep.groupBy { it.end.atZone(zone).toLocalDate() }
        val saved = dao.raw().associateBy { it.date }
        (heartRate.keys + hrv.keys + spo2.keys + sleep.keys).filter { !it.isBefore(first) }.forEach { date ->
            val new = DayRaw(
                heartRate[date].orEmpty(),
                hrv[date].orEmpty(),
                spo2[date].orEmpty(),
                sleep[date].orEmpty(),
            )
            val old = saved[date.toString()]?.let { RawCodec.decode(it.data) }
            val merged = (old ?: DayRaw()).plus(new)
            if (merged != old) dao.insertRaw(RawEntity(date.toString(), RawCodec.encode(merged)))
        }
    }
}
