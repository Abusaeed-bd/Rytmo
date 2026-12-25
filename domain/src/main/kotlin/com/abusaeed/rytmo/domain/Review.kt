package com.abusaeed.rytmo.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

enum class Measure { RECOVERY, ASLEEP, HRV, SLEEP_HR, LOAD, STEPS }

private fun measure(day: DaySummary, what: Measure, days: List<DaySummary>, needMin: Int): Double? = when (what) {
    Measure.RECOVERY -> (RecoveryScore.compute(day.date, days, needMin) as? Recovery.Ready)?.score?.toDouble()
    Measure.ASLEEP -> day.asleepMin?.toDouble()
    Measure.HRV -> day.hrvMs
    Measure.SLEEP_HR -> day.sleepHr
    Measure.LOAD -> day.load
    Measure.STEPS -> day.steps?.toDouble()
}

private fun median(values: List<Double>): Double {
    val sorted = values.sorted()
    val middle = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2
}

/** One measure over a stretch of days and over the equally long stretch before it. */
data class Change(val measure: Measure, val now: Double?, val before: Double?, val nowDays: Int, val beforeDays: Int)

object Compare {
    /** A quarter of the stretch, and never fewer than 7 days, must have data to give an average. */
    fun minimum(length: Int) = maxOf(7, length / 4)

    fun windows(today: LocalDate, days: List<DaySummary>, length: Int, needMin: Int): List<Change> =
        Measure.entries.map { what ->
            // Steps and load of today are not complete yet.
            val end = if (what == Measure.LOAD || what == Measure.STEPS) today.minusDays(1) else today
            fun values(last: LocalDate): List<Double> {
                val first = last.minusDays(length - 1L)
                return days.filter { !it.date.isBefore(first) && !it.date.isAfter(last) }
                    .mapNotNull { measure(it, what, days, needMin) }
            }
            val now = values(end)
            val before = values(end.minusDays(length.toLong()))
            fun average(list: List<Double>) = if (list.size >= minimum(length)) list.average() else null
            Change(what, average(now), average(before), now.size, before.size)
        }
}

/** The band's stress number averaged over each hour of one day; null where there was too little. */
data class StressDay(val date: LocalDate, val hours: List<Double?>)

object StressMap {
    private const val MIN_READINGS = 5
    private const val MIN_DAYS = 3

    fun of(samples: List<Sample>, zone: ZoneId, from: LocalDate, to: LocalDate): List<StressDay> {
        val byHour = samples.groupBy {
            val at = it.time.atZone(zone)
            at.toLocalDate() to at.hour
        }
        return generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.map { date ->
            StressDay(
                date,
                (0..23).map { hour ->
                    byHour[date to hour]?.takeIf { it.size >= MIN_READINGS }?.map { it.value }?.average()
                },
            )
        }.toList()
    }

    /** The hour of the day that is highest on average, among hours seen on at least three days. */
    fun busiestHour(days: List<StressDay>): Int? = (0..23)
        .mapNotNull { hour ->
            val values = days.mapNotNull { it.hours[hour] }
            if (values.size < MIN_DAYS) null else hour to values.average()
        }
        .maxByOrNull { it.second }?.first
}

/** One thing tried for a set number of days: keep a habit, or keep away from it. */
data class Experiment(val habit: String, val wanted: Boolean, val start: LocalDate, val days: Int)

data class ExperimentMetric(val metric: Metric, val before: Double?, val during: Double?, val beforeNights: Int, val duringNights: Int)

data class ExperimentResult(
    /** 1 on the first day; more than the length once it is over. */
    val day: Int,
    val finished: Boolean,
    /** Days ticked in the journal on which the plan was kept, and on which it was not. */
    val kept: Int,
    val missed: Int,
    val metrics: List<ExperimentMetric>,
)

object Experiments {
    const val MIN_NIGHTS = 4
    private const val BEFORE_DAYS = 14L

    /**
     * The nights after the days on which the plan was kept, against the nights of the two weeks
     * before it began. A day with nothing ticked in the journal is not counted either way.
     */
    fun evaluate(
        plan: Experiment,
        journal: Map<LocalDate, Set<String>>,
        days: List<DaySummary>,
        today: LocalDate,
    ): ExperimentResult {
        val byDate = days.associateBy { it.date }
        val planDays = (0 until plan.days).map { plan.start.plusDays(it.toLong()) }.filter { !it.isAfter(today) }
        val ticked = planDays.filter { !journal[it].isNullOrEmpty() }
        val kept = ticked.filter { (plan.habit in journal.getValue(it)) == plan.wanted }
        // The night dated on the first day ended before the experiment began.
        val beforeNights = (0 until BEFORE_DAYS).mapNotNull { byDate[plan.start.minusDays(it)] }
        val duringNights = kept.mapNotNull { byDate[it.plusDays(1)] }
        val metrics = Metric.entries.map { metric ->
            fun values(nights: List<DaySummary>) = nights.mapNotNull {
                when (metric) {
                    Metric.HRV -> it.hrvMs
                    Metric.SLEEP_HR -> it.sleepHr
                    Metric.ASLEEP -> it.asleepMin?.toDouble()
                }
            }
            val before = values(beforeNights)
            val during = values(duringNights)
            ExperimentMetric(
                metric,
                before.takeIf { it.size >= MIN_NIGHTS }?.average(),
                during.takeIf { it.size >= MIN_NIGHTS }?.average(),
                before.size, during.size,
            )
        }
        val day = ChronoUnit.DAYS.between(plan.start, today).toInt() + 1
        // The last night ends the morning after the last day.
        return ExperimentResult(day, day > plan.days, kept.size, ticked.size - kept.size, metrics)
    }
}

/** What tomorrow's Recovery could be after [asleepMin] of sleep. */
data class Outlook(val asleepMin: Int, val likely: Int, val low: Int, val high: Int)

object Forecasting {
    private const val RECENT_DAYS = 7L
    const val MIN_RECENT = 3

    /**
     * The Recovery formula itself, run for tomorrow. "Likely" assumes HRV and sleeping heart rate at
     * their average of the last seven nights; "low" and "high" use the worst and best of those nights.
     * Null until Recovery has enough history.
     */
    fun tomorrow(today: LocalDate, days: List<DaySummary>, needMin: Int, sleeps: List<Int>): List<Outlook>? {
        val recent = days.filter { !it.date.isAfter(today) && it.date.isAfter(today.minusDays(RECENT_DAYS)) }
        val hrv = recent.mapNotNull { it.hrvMs }
        val heart = recent.mapNotNull { it.sleepHr }
        if (hrv.size < MIN_RECENT || heart.size < MIN_RECENT) return null
        val date = today.plusDays(1)
        val past = days.filter { !it.date.isAfter(today) }
        fun score(v: Double, h: Double, asleep: Int): Int? = (
            RecoveryScore.compute(date, past + DaySummary(date, asleepMin = asleep, hrvMs = v, sleepHr = h), needMin)
                as? Recovery.Ready
            )?.score
        return sleeps.map { asleep ->
            Outlook(
                asleep,
                score(hrv.average(), heart.average(), asleep) ?: return null,
                score(hrv.min(), heart.max(), asleep) ?: return null,
                score(hrv.max(), heart.min(), asleep) ?: return null,
            )
        }
    }
}

/** When a person usually sleeps, from the last 28 nights. Times are minutes after midnight. */
data class BodyClock(
    val nights: Int,
    val bed: Int,
    val wake: Int,
    /** How far bed time usually is from the typical one, in minutes. */
    val spread: Int,
    /** Minutes later the middle of sleep is on Friday and Saturday mornings; null if too few of either. */
    val weekendShift: Int?,
) {
    companion object {
        const val MIN_NIGHTS = 7
        private const val MIN_EACH = 3

        fun of(today: LocalDate, days: List<DaySummary>, zone: ZoneId): BodyClock? {
            val nights = days.filter {
                !it.date.isAfter(today) && it.date.isAfter(today.minusDays(RecoveryScore.WINDOW_DAYS)) &&
                    it.bedTime != null && it.wakeTime != null
            }
            if (nights.size < MIN_NIGHTS) return null
            // Counted from noon, so that times on both sides of midnight stay together.
            fun fromNoon(night: DaySummary, bed: Boolean): Double {
                val at = (if (bed) night.bedTime!! else night.wakeTime!!).atZone(zone)
                return ((at.hour * 60 + at.minute + 720) % 1440).toDouble()
            }
            fun clock(value: Double) = ((value.roundToInt() + 720) % 1440)
            val bed = median(nights.map { fromNoon(it, true) })
            val wake = median(nights.map { fromNoon(it, false) })
            val spread = nights.map { abs(fromNoon(it, true) - bed) }.average().roundToInt()
            fun middle(night: DaySummary) = (fromNoon(night, true) + fromNoon(night, false)) / 2
            val (weekend, week) = nights.partition {
                it.date.dayOfWeek == DayOfWeek.FRIDAY || it.date.dayOfWeek == DayOfWeek.SATURDAY
            }
            val shift = if (weekend.size < MIN_EACH || week.size < MIN_EACH) {
                null
            } else {
                (median(weekend.map(::middle)) - median(week.map(::middle))).roundToInt()
            }
            return BodyClock(nights.size, clock(bed), clock(wake), spread, shift)
        }
    }
}

/** The person's own usual range of one measure over the last 28 days. */
data class Usual(val measure: Measure, val low: Double, val high: Double, val days: Int)

enum class Response { ENOUGH_SLEEP, EARLY_BED, HARD_DAY }

/** Average Recovery of the mornings after something happened, and after it did not. */
data class Pattern(val response: Response, val with: Double, val without: Double, val daysWith: Int, val daysWithout: Int)

object BodyModel {
    const val MIN_DAYS = 14
    private const val MIN_EACH = 4
    private const val HISTORY = 90L

    /** The middle half of the last 28 days, for each measure with at least 14 of them. */
    fun usual(today: LocalDate, days: List<DaySummary>, needMin: Int): List<Usual> {
        val window = days.filter { it.date.isBefore(today) && !it.date.isBefore(today.minusDays(RecoveryScore.WINDOW_DAYS)) }
        return listOf(Measure.ASLEEP, Measure.HRV, Measure.SLEEP_HR, Measure.LOAD, Measure.STEPS).mapNotNull { what ->
            val values = window.mapNotNull { measure(it, what, days, needMin) }.sorted()
            if (values.size < MIN_DAYS) return@mapNotNull null
            Usual(what, values[(values.size - 1) / 4], values[((values.size - 1) * 3 + 3) / 4], values.size)
        }
    }

    /**
     * How Recovery differed after some things, over up to 90 days. These go together; that does not
     * show that one causes the other. Differences under 5 points are left out.
     */
    fun patterns(today: LocalDate, days: List<DaySummary>, needMin: Int, zone: ZoneId): List<Pattern> {
        val byDate = days.associateBy { it.date }
        val scored = days.filter { !it.date.isAfter(today) && it.date.isAfter(today.minusDays(HISTORY)) }
            .mapNotNull { day -> measure(day, Measure.RECOVERY, days, needMin)?.let { day to it } }
        val beds = scored.mapNotNull { (day, _) -> day.bedTime?.let { minutesFromNoon(it.atZone(zone).toLocalTime().toSecondOfDay() / 60) } }
        val usualBed = if (beds.isEmpty()) null else median(beds)
        val loads = scored.mapNotNull { (day, _) -> byDate[day.date.minusDays(1)]?.load }
        val usualLoad = if (loads.isEmpty()) null else median(loads)

        fun pattern(response: Response, happened: (DaySummary) -> Boolean?): Pattern? {
            val judged = scored.mapNotNull { (day, score) -> happened(day)?.let { it to score } }
            val with = judged.filter { it.first }.map { it.second }
            val without = judged.filter { !it.first }.map { it.second }
            if (with.size < MIN_EACH || without.size < MIN_EACH) return null
            if (abs(with.average() - without.average()) < 5) return null
            return Pattern(response, with.average(), without.average(), with.size, without.size)
        }
        return listOfNotNull(
            // Sleep is part of the Recovery formula, so this one is partly built in.
            pattern(Response.ENOUGH_SLEEP) { day -> day.asleepMin?.let { it >= needMin - 30 } },
            pattern(Response.EARLY_BED) { day ->
                val bed = day.bedTime?.let { minutesFromNoon(it.atZone(zone).toLocalTime().toSecondOfDay() / 60) }
                if (bed == null || usualBed == null) null else bed <= usualBed
            },
            pattern(Response.HARD_DAY) { day ->
                val load = byDate[day.date.minusDays(1)]?.load
                if (load == null || usualLoad == null) null else load > maxOf(usualLoad * 1.3, usualLoad + 2)
            },
        )
    }

    private fun minutesFromNoon(minuteOfDay: Int) = ((minuteOfDay + 720) % 1440).toDouble()
}
