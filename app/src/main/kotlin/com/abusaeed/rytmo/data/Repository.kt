package com.abusaeed.rytmo.data

import kotlin.math.roundToInt
import com.abusaeed.rytmo.domain.Sources
import com.abusaeed.rytmo.domain.Biokoop
import com.abusaeed.rytmo.domain.DayData
import com.abusaeed.rytmo.domain.DayRaw
import com.abusaeed.rytmo.domain.DaySummary
import com.abusaeed.rytmo.domain.Load
import com.abusaeed.rytmo.domain.RawCodec
import com.abusaeed.rytmo.domain.RawData
import com.abusaeed.rytmo.domain.Sample
import com.abusaeed.rytmo.domain.Summarizer
import com.abusaeed.rytmo.domain.keeping
import com.abusaeed.rytmo.domain.withBand
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class SyncResult(val days: List<DaySummary>, val today: DayData)

class Repository(private val health: HealthSource, private val dao: DayDao, private val settings: Settings) {

    suspend fun stored(): List<DaySummary> = dao.all().map { it.toDomain() }

    suspend fun savedDay(date: LocalDate): DayRaw =
        dao.raw(date.toString())?.let { RawCodec.decode(it.data) } ?: DayRaw()

    /** The band's stress readings saved from [first] on. */
    suspend fun heartBetween(from: Instant, to: Instant): Int? = withContext(Dispatchers.Default) {
        val zone = ZoneId.systemDefault()
        val days = setOf(from.atZone(zone).toLocalDate(), to.atZone(zone).toLocalDate())
        val readings = days.flatMap { day -> dao.raw(day.toString())?.let { RawCodec.decode(it.data).heartRate }.orEmpty() }
        Sources.preferred(readings).filter { it.time >= from && it.time <= to }
            .takeIf { it.isNotEmpty() }
            ?.let { list -> list.map { it.value }.average().roundToInt() }
    }

    suspend fun savedStress(first: LocalDate): List<Sample> = withContext(Dispatchers.Default) {
        dao.raw().filter { it.date >= first.toString() }.flatMap { RawCodec.decode(it.data).stress }
    }

    /** Re-reads the readable window. Saved days are updated, never removed. */
    suspend fun sync(granted: Set<String>): SyncResult = withContext(Dispatchers.Default) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        // Without the history permission only about 30 days can be read.
        val first = today.minusDays(if (health.hasHistory(granted)) 89L else 28L)
        val from = first.minusDays(1).atTime(18, 0).atZone(zone).toInstant()

        val band = bandReadings(first.minusDays(1))
        val read = health.read(granted, from, Instant.now())
        val raw = read.copy(
            heartRate = read.heartRate + band.heartRate,
            hrv = read.hrv + band.hrv,
            spo2 = read.spo2 + band.spo2,
            sleep = read.sleep + band.sleep,
        )
        val saved = stored().associateBy { it.date }
        val days = Summarizer.summarize(raw, zone, first, today, Load.maxHeartRate(settings.age))
            .map { day -> saved[day.date]?.let { day.keeping(it) } ?: day }
        dao.insert(days.map { it.toEntity() })
        saveReadings(read, zone, first)

        SyncResult(stored(), health.day(granted, today, zone).withBand(band, zone))
    }

    private suspend fun saveReadings(raw: RawData, zone: ZoneId, first: LocalDate, bandStress: List<Sample> = emptyList()) {
        val heartRate = raw.heartRate.groupBy { it.time.atZone(zone).toLocalDate() }
        val hrv = raw.hrv.groupBy { it.time.atZone(zone).toLocalDate() }
        val spo2 = raw.spo2.groupBy { it.time.atZone(zone).toLocalDate() }
        val sleep = raw.sleep.groupBy { it.end.atZone(zone).toLocalDate() }
        val stress = bandStress.groupBy { it.time.atZone(zone).toLocalDate() }
        writing.withLock {
            val saved = dao.raw().associateBy { it.date }
            (heartRate.keys + hrv.keys + spo2.keys + sleep.keys + stress.keys).filter { !it.isBefore(first) }.forEach { date ->
                val new = DayRaw(
                    heartRate[date].orEmpty(),
                    hrv[date].orEmpty(),
                    spo2[date].orEmpty(),
                    sleep[date].orEmpty(),
                    stress[date].orEmpty(),
                )
                val old = saved[date.toString()]?.let { RawCodec.decode(it.data) }
                val merged = (old ?: DayRaw()).plus(new)
                if (merged != old) dao.insertRaw(RawEntity(date.toString(), RawCodec.encode(merged)))
            }
        }
    }

    /** Saves what was read from the band itself, beside what Health Connect gave. */
    suspend fun saveBand(readings: DayRaw) = withContext(Dispatchers.Default) {
        val zone = ZoneId.systemDefault()
        saveReadings(
            RawData(readings.heartRate, readings.hrv, readings.spo2, sleep = readings.sleep),
            zone,
            LocalDate.MIN,
            readings.stress,
        )
    }

    /** The saved readings that came from the band itself, from [first] on. */
    private suspend fun bandReadings(first: LocalDate): DayRaw {
        var all = DayRaw()
        dao.raw().filter { it.date >= first.toString() }.forEach { row ->
            val day = RawCodec.decode(row.data)
            all = DayRaw(
                all.heartRate + day.heartRate.filter { it.source == Biokoop.SOURCE },
                all.hrv + day.hrv.filter { it.source == Biokoop.SOURCE },
                all.spo2 + day.spo2.filter { it.source == Biokoop.SOURCE },
                all.sleep + day.sleep.filter { it.source == Biokoop.SOURCE },
                all.stress + day.stress,
            )
        }
        return all
    }

    private companion object {
        val writing = Mutex()
    }
}
