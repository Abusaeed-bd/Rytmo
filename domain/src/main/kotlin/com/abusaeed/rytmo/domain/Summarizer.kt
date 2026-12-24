package com.abusaeed.rytmo.domain

import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Turns raw records into one summary per local day. */
object Summarizer {
    // A night belongs to the day you wake up: it starts between 18:00 the evening
    // before and 12:00 that day. Sleep starting in the afternoon is treated as a nap.
    private val NIGHT_FROM: LocalTime = LocalTime.of(18, 0)
    private val NIGHT_UNTIL: LocalTime = LocalTime.NOON

    // Fewer readings than this cannot describe a whole night.
    const val MIN_HEART_RATE_READINGS = 20

    private val ASLEEP = setOf(StageType.LIGHT, StageType.DEEP, StageType.REM, StageType.ASLEEP)

    fun summarize(
        raw: RawData,
        zone: ZoneId,
        from: LocalDate,
        to: LocalDate,
        maxHeartRate: Double? = null,
    ): List<DaySummary> {
        fun dateOf(sample: Sample) = sample.time.atZone(zone).toLocalDate()

        val stepsByDay = raw.steps.filter { it.value >= 0 }.groupBy(::dateOf)
        val kcalByDay = raw.activeKcal.filter { it.value >= 0 }.groupBy(::dateOf)
        val heartRate = raw.heartRate.filter { it.value in 25.0..250.0 }.sortedBy { it.time }
        val heartRateByDay = heartRate.groupBy(::dateOf)
        val hrv = raw.hrv.filter { it.value > 0 }.sortedBy { it.time }
        val spo2 = raw.spo2.filter { it.value in 50.0..100.0 }.sortedBy { it.time }

        val days = generateSequence(from) { it.plusDays(1) }
            .takeWhile { !it.isAfter(to) }
            .map { date ->
                val windowStart = date.minusDays(1).atTime(NIGHT_FROM).atZone(zone).toInstant()
                val windowEnd = date.atTime(NIGHT_UNTIL).atZone(zone).toInstant()
                val night = Sources.preferredSleep(
                    raw.sleep.filter {
                        it.end.isAfter(it.start) && !it.start.isBefore(windowStart) && it.start.isBefore(windowEnd)
                    },
                )
                val inBed = merge(night.map { Span(it.start, it.end) })

                fun duringSleep(samples: List<Sample>) = Sources.preferred(
                    samples.filter { s -> inBed.any { !s.time.isBefore(it.start) && !s.time.isAfter(it.end) } },
                )

                val steps = Sources.preferredTotal(stepsByDay[date].orEmpty())

                val base = DaySummary(
                    date = date,
                    hrvMs = duringSleep(hrv).map { it.value }.averageOrNull(),
                    sleepHr = duringSleep(heartRate)
                        .takeIf { it.size >= MIN_HEART_RATE_READINGS }
                        ?.map { it.value }?.medianOrNull(),
                    spo2 = duringSleep(spo2).map { it.value }.averageOrNull(),
                    steps = steps.takeIf { it.isNotEmpty() }?.sumOf { it.value }?.toLong(),
                    stepsSource = steps.firstOrNull()?.source,
                    activeKcal = Sources.preferredTotal(kcalByDay[date].orEmpty())
                        .takeIf { it.isNotEmpty() }?.sumOf { it.value },
                )
                if (night.isEmpty()) base else withSleep(base, night, inBed)
            }
            .toList()

        // Load needs the usual sleeping heart rate, so it is added once every night is known.
        return days.map { day ->
            val max = maxHeartRate ?: return@map day
            val rest = Load.restingHeartRate(days, day.date) ?: return@map day
            day.copy(load = Load.compute(Sources.preferred(heartRateByDay[day.date].orEmpty()), max, rest)?.load)
        }.filterNot { it.isEmpty }
    }

    private fun withSleep(day: DaySummary, night: List<SleepSession>, inBed: List<Span>): DaySummary {
        val stages = night.flatMap { it.stages }.filter { it.end.isAfter(it.start) }
        fun minutesOf(types: Set<StageType>) =
            minutes(merge(stages.filter { it.type in types }.map { Span(it.start, it.end) }))

        val inBedMin = minutes(inBed)
        val hasStages = stages.any { it.type in ASLEEP }
        // Without stage records only the session length is known.
        val asleep = if (hasStages) minOf(minutesOf(ASLEEP), inBedMin) else inBedMin
        return day.copy(
            inBedMin = inBedMin,
            asleepMin = asleep,
            awakeMin = if (hasStages) inBedMin - asleep else null,
            deepMin = if (hasStages) minutesOf(setOf(StageType.DEEP)) else null,
            remMin = if (hasStages) minutesOf(setOf(StageType.REM)) else null,
            lightMin = if (hasStages) minutesOf(setOf(StageType.LIGHT)) else null,
            bedTime = inBed.first().start,
            wakeTime = inBed.last().end,
            sleepSource = night.first().source,
        )
    }

    /** Joins overlapping spans so the same minute is never counted twice. */
    fun merge(spans: List<Span>): List<Span> {
        val result = mutableListOf<Span>()
        for (span in spans.sortedBy { it.start }) {
            val last = result.lastOrNull()
            if (last != null && !span.start.isAfter(last.end)) {
                if (span.end.isAfter(last.end)) result[result.lastIndex] = Span(last.start, span.end)
            } else {
                result += span
            }
        }
        return result
    }

    private fun minutes(spans: List<Span>): Int =
        (spans.sumOf { Duration.between(it.start, it.end).seconds } / 60).toInt()

    private fun List<Double>.averageOrNull(): Double? = if (isEmpty()) null else average()

    private fun List<Double>.medianOrNull(): Double? {
        if (isEmpty()) return null
        val s = sorted()
        return if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2
    }
}
