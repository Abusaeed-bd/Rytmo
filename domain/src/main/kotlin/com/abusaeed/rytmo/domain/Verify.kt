package com.abusaeed.rytmo.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * A plain text file for checking one source against another: what each app or the band gave, day by
 * day, then the readings themselves. It holds readings and times only, nothing about who they belong to.
 */
object Verify {
    /** How many of the latest days are listed reading by reading. */
    const val DETAIL_DAYS = 7L

    fun report(
        days: Map<LocalDate, DayRaw>,
        /** Step counts as Health Connect gave them, each with its source. */
        steps: List<Sample>,
        /** Step counts the band itself gave in the last read, one per minute. */
        bandSteps: List<Sample>,
        today: LocalDate,
        zone: ZoneId,
    ): String {
        val date = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ENGLISH)
        val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH).withZone(zone)
        fun dayOf(time: Instant) = time.atZone(zone).toLocalDate()
        val allSteps = steps + bandSteps
        val stepsByDay = allSteps.groupBy { dayOf(it.time) }
        val dates = (days.keys + stepsByDay.keys).filter { !it.isAfter(today) }.sortedDescending()
        val out = StringBuilder()
        out.appendLine("Abeat check report, formula v${Formula.VERSION}, time zone $zone")

        out.appendLine()
        out.appendLine("[daily] date,kind,source,readings,lowest,average,highest")
        dates.forEach { day ->
            val raw = days[day] ?: DayRaw()
            listOf("heart" to raw.heartRate, "hrv" to raw.hrv, "spo2" to raw.spo2, "stress" to raw.stress)
                .forEach { (kind, list) ->
                    list.groupBy { it.source }.toSortedMap().forEach { (source, own) ->
                        val values = own.map { it.value }
                        out.appendLine(
                            "${date.format(day)},$kind,$source,${own.size},${number(values.min())}," +
                                "${number(values.average())},${number(values.max())}",
                        )
                    }
                }
        }

        out.appendLine()
        out.appendLine("[sleep] date,source,start,end,minutes_deep,minutes_rem,minutes_light,minutes_asleep_unstaged,minutes_awake")
        dates.forEach { day ->
            days[day]?.sleep.orEmpty().sortedWith(compareBy({ it.source }, { it.start })).forEach { session ->
                fun minutes(type: StageType) = session.stages.filter { it.type == type }
                    .sumOf { Duration.between(it.start, it.end).toMinutes() }
                out.appendLine(
                    "${date.format(day)},${session.source},${stamp.format(session.start)},${stamp.format(session.end)}," +
                        listOf(StageType.DEEP, StageType.REM, StageType.LIGHT, StageType.ASLEEP, StageType.AWAKE)
                            .joinToString(",") { minutes(it).toString() },
                )
            }
        }

        out.appendLine()
        out.appendLine("[steps] date,hour,source,steps")
        dates.forEach { day ->
            stepsByDay[day].orEmpty()
                .groupBy { it.time.atZone(zone).hour to it.source }
                .entries.sortedWith(compareBy({ it.key.first }, { it.key.second }))
                .forEach { (key, list) ->
                    val total = list.sumOf { it.value }
                    if (total > 0) out.appendLine("${date.format(day)},${key.first},${key.second},${number(total)}")
                }
        }

        out.appendLine()
        out.appendLine("[readings] time,kind,source,value")
        val from = today.minusDays(DETAIL_DAYS - 1)
        dates.filter { !it.isBefore(from) }.forEach { day ->
            val raw = days[day] ?: return@forEach
            listOf("heart" to raw.heartRate, "hrv" to raw.hrv, "spo2" to raw.spo2, "stress" to raw.stress)
                .forEach { (kind, list) ->
                    list.sortedWith(compareBy({ it.time }, { it.source })).forEach {
                        out.appendLine("${stamp.format(it.time)},$kind,${it.source},${number(it.value)}")
                    }
                }
        }
        return out.toString()
    }

    private fun number(value: Double): String =
        if (value == Math.rint(value)) value.toLong().toString() else String.format(Locale.ENGLISH, "%.1f", value)
}
