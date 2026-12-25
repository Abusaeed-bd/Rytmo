package com.abusaeed.rytmo.domain

import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** The readings of one day, kept so that new formulas can be applied to old days. */
data class DayRaw(
    val heartRate: List<Sample> = emptyList(),
    val hrv: List<Sample> = emptyList(),
    val spo2: List<Sample> = emptyList(),
    val sleep: List<SleepSession> = emptyList(),
    /** The band's own stress number, one reading a minute. Only the band gives it. */
    val stress: List<Sample> = emptyList(),
) {
    val isEmpty get() = heartRate.isEmpty() && hrv.isEmpty() && spo2.isEmpty() && sleep.isEmpty() && stress.isEmpty()

    /** Nothing already saved is lost just because an app no longer offers it. */
    fun plus(newer: DayRaw): DayRaw {
        fun merge(old: List<Sample>, new: List<Sample>) =
            (old + new).associateBy { it.time to it.source }.values.sortedWith(compareBy({ it.time }, { it.source }))
        val rewritten = newer.sleep.map { it.source }.toSet()
        return DayRaw(
            merge(heartRate, newer.heartRate),
            merge(hrv, newer.hrv),
            merge(spo2, newer.spo2),
            (sleep.filter { it.source !in rewritten } + newer.sleep).sortedBy { it.start },
            merge(stress, newer.stress),
        )
    }
}

/** A small compressed text form: one reading per line. */
object RawCodec {
    fun encode(day: DayRaw): ByteArray {
        val bytes = ByteArrayOutputStream()
        GZIPOutputStream(bytes).bufferedWriter().use { out ->
            fun samples(tag: String, list: List<Sample>) = list.forEach {
                out.write("$tag|${it.time.toEpochMilli()}|${it.value}|${it.source}\n")
            }
            samples("H", day.heartRate)
            samples("V", day.hrv)
            samples("O", day.spo2)
            samples("K", day.stress)
            day.sleep.forEach { session ->
                out.write("S|${session.start.toEpochMilli()}|${session.end.toEpochMilli()}|${session.source}\n")
                session.stages.forEach {
                    out.write("T|${it.start.toEpochMilli()}|${it.end.toEpochMilli()}|${it.type}\n")
                }
            }
        }
        return bytes.toByteArray()
    }

    fun decode(data: ByteArray): DayRaw {
        val heartRate = mutableListOf<Sample>()
        val hrv = mutableListOf<Sample>()
        val spo2 = mutableListOf<Sample>()
        val sleep = mutableListOf<SleepSession>()
        val stress = mutableListOf<Sample>()
        fun time(text: String) = Instant.ofEpochMilli(text.toLong())
        GZIPInputStream(data.inputStream()).bufferedReader().forEachLine { line ->
            val part = line.split('|')
            if (part.size != 4) return@forEachLine
            when (part[0]) {
                "H" -> heartRate += Sample(time(part[1]), part[2].toDouble(), part[3])
                "V" -> hrv += Sample(time(part[1]), part[2].toDouble(), part[3])
                "O" -> spo2 += Sample(time(part[1]), part[2].toDouble(), part[3])
                "K" -> stress += Sample(time(part[1]), part[2].toDouble(), part[3])
                "S" -> sleep += SleepSession(time(part[1]), time(part[2]), emptyList(), part[3])
                "T" -> sleep.lastOrNull()?.let {
                    sleep[sleep.lastIndex] =
                        it.copy(stages = it.stages + StageSpan(time(part[1]), time(part[2]), StageType.valueOf(part[3])))
                }
            }
        }
        return DayRaw(heartRate, hrv, spo2, sleep, stress)
    }
}

/** A newly read day replaces old values, but a value that is now missing stays as saved. */
fun DaySummary.keeping(saved: DaySummary): DaySummary {
    val night = if (asleepMin != null) this else saved
    val walked = if (steps != null) this else saved
    return copy(
        asleepMin = night.asleepMin,
        inBedMin = night.inBedMin,
        awakeMin = night.awakeMin,
        deepMin = night.deepMin,
        remMin = night.remMin,
        lightMin = night.lightMin,
        bedTime = night.bedTime,
        wakeTime = night.wakeTime,
        sleepSource = night.sleepSource,
        steps = walked.steps,
        stepsSource = walked.stepsSource,
        hrvMs = hrvMs ?: saved.hrvMs,
        sleepHr = sleepHr ?: saved.sleepHr,
        spo2 = spo2 ?: saved.spo2,
        activeKcal = activeKcal ?: saved.activeKcal,
        load = load ?: saved.load,
    )
}
