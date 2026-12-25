package com.abusaeed.rytmo.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Everything Health Connect returns for one day, without any interpretation. */
enum class DataType(val unit: String, val isTotal: Boolean) {
    HEART_RATE("bpm", false),
    HRV("ms", false),
    SPO2("%", false),
    RESTING_HR("bpm", false),
    STEPS("steps", true),
    DISTANCE("m", true),
    ACTIVE_KCAL("kcal", true),
    EXERCISE("min", true),
}

data class DayData(
    val date: LocalDate,
    val readings: Map<DataType, List<Sample>>,
    val sleep: List<SleepSession>,
    val notAllowed: Set<DataType>,
    val sleepAllowed: Boolean,
    /** From the band itself; Health Connect has no such reading. */
    val stress: List<Sample> = emptyList(),
)

/** The day as Health Connect gave it, with what Rytmo read from the band itself added. */
fun DayData.withBand(band: DayRaw, zone: ZoneId): DayData {
    fun today(samples: List<Sample>) = samples.filter { it.time.atZone(zone).toLocalDate() == date }
    val added = mapOf(
        DataType.HEART_RATE to today(band.heartRate),
        DataType.HRV to today(band.hrv),
        DataType.SPO2 to today(band.spo2),
    )
    return copy(
        readings = readings + added.filterValues { it.isNotEmpty() }
            .mapValues { (type, list) -> readings[type].orEmpty() + list },
        sleep = sleep + band.sleep.filter { it.end.atZone(zone).toLocalDate() == date },
        stress = today(band.stress),
    )
}

data class SourceStats(
    val source: String,
    val readings: List<Sample>,
    val first: Instant,
    val last: Instant,
    val min: Double,
    val average: Double,
    val max: Double,
    val total: Double,
)

object DataCheck {
    private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    /** Sources are kept apart so it is visible who wrote what. */
    fun bySource(samples: List<Sample>): List<SourceStats> =
        samples.groupBy { it.source }.toSortedMap().map { (source, list) ->
            val sorted = list.sortedBy { it.time }
            val values = sorted.map { it.value }
            SourceStats(
                source, sorted, sorted.first().time, sorted.last().time,
                values.min(), values.average(), values.max(), values.sum(),
            )
        }

    fun time(instant: Instant, zone: ZoneId): String = TIME.format(instant.atZone(zone))

    /** "04:49=35" items, a few per line. */
    fun readingLines(samples: List<Sample>, zone: ZoneId, perLine: Int): String =
        samples.chunked(perLine).joinToString("\n") { line ->
            line.joinToString("   ") { "${time(it.time, zone)}=${it.value.roundToInt()}" }
        }

    /** Plain text the owner can copy and share to compare with another app. */
    fun report(day: DayData, zone: ZoneId): String = buildString {
        appendLine("Abeat Insight data check ${day.date} ($zone)")
        for (type in DataType.entries) {
            appendLine("== $type (${type.unit})")
            if (type in day.notAllowed) {
                appendLine("not allowed")
                continue
            }
            val sources = bySource(day.readings[type].orEmpty())
            if (sources.isEmpty()) appendLine("no data")
            for (s in sources) {
                val range = "n=${s.readings.size} ${time(s.first, zone)}..${time(s.last, zone)}"
                val numbers = if (type.isTotal) {
                    "total ${s.total.roundToInt()}"
                } else {
                    "min ${s.min.roundToInt()} avg ${s.average.roundToInt()} max ${s.max.roundToInt()}"
                }
                appendLine("${s.source}: $range $numbers")
                when (type) {
                    // Heart rate has hundreds of readings, so it is shortened by hour.
                    DataType.HEART_RATE -> s.readings.groupBy { it.time.atZone(zone).hour }.toSortedMap()
                        .forEach { (hour, list) ->
                            val v = list.map { it.value }
                            appendLine(
                                "  %02dh avg %d min %d max %d n=%d".format(
                                    Locale.ENGLISH, hour, v.average().roundToInt(),
                                    v.min().roundToInt(), v.max().roundToInt(), v.size,
                                ),
                            )
                        }
                    DataType.HRV, DataType.SPO2, DataType.RESTING_HR, DataType.EXERCISE ->
                        appendLine(readingLines(s.readings, zone, 6))
                    else -> Unit
                }
            }
        }
        appendLine("== SLEEP")
        when {
            !day.sleepAllowed -> appendLine("not allowed")
            day.sleep.isEmpty() -> appendLine("no data")
        }
        for (session in day.sleep.sortedBy { it.start }) {
            appendLine(
                "${session.source}: ${time(session.start, zone)}..${time(session.end, zone)} " +
                    "(${minutes(session.start, session.end)} min) stages=${session.stages.size}",
            )
            for (stage in session.stages.sortedBy { it.start }) {
                appendLine("  ${time(stage.start, zone)} ${stage.type} ${minutes(stage.start, stage.end)}")
            }
        }
    }

    fun minutes(start: Instant, end: Instant): Long = (end.epochSecond - start.epochSecond) / 60
}
