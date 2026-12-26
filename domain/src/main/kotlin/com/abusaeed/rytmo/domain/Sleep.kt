package com.abusaeed.rytmo.domain

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class SleepScore(val score: Int, val duration: Int, val restorative: Int?, val continuity: Int)

enum class SleepPartKind { DURATION, RESTORATIVE, CONTINUITY }

data class Range(val low: Double, val high: Double)

object SleepAnalysis {
    /** Deep plus REM worth a full mark, as a share of the sleep need (180 of 480 minutes). */
    private const val RESTORATIVE_SHARE = 0.375
    private const val WEEK = 7L
    private const val TYPICAL_NIGHTS = 5

    /** Draft: 60% duration, 25% deep + REM, 15% unbroken. Without stages: 80% and 20%. */
    fun score(day: DaySummary, needMin: Int): SleepScore? {
        val asleep = day.asleepMin ?: return null
        val inBed = day.inBedMin ?: asleep
        val duration = percent(asleep.toDouble() / needMin)
        val continuity = if (inBed > 0) percent(asleep.toDouble() / inBed) else 0
        val restorative = if (day.deepMin != null && day.remMin != null) {
            percent((day.deepMin + day.remMin) / (needMin * RESTORATIVE_SHARE))
        } else {
            null
        }
        val total = if (restorative == null) {
            0.8 * duration + 0.2 * continuity
        } else {
            0.6 * duration + 0.25 * restorative + 0.15 * continuity
        }
        return SleepScore(total.roundToInt(), duration, restorative, continuity)
    }

    /** The part that cost the most points, and how many; null if nothing was lost. */
    fun biggestLoss(score: SleepScore): Pair<SleepPartKind, Int>? {
        val staged = score.restorative != null
        val lost = listOfNotNull(
            SleepPartKind.DURATION to (if (staged) 0.6 else 0.8) * (100 - score.duration),
            score.restorative?.let { SleepPartKind.RESTORATIVE to 0.25 * (100 - it) },
            SleepPartKind.CONTINUITY to (if (staged) 0.15 else 0.2) * (100 - score.continuity),
        ).maxBy { it.second }
        return lost.second.roundToInt().takeIf { it > 0 }?.let { lost.first to it }
    }

    /** Minutes short of the need, added up over the nights recorded in the last week. */
    fun debt(today: LocalDate, days: List<DaySummary>, needMin: Int): Pair<Int, Int>? {
        val nights = week(today, days).mapNotNull { it.asleepMin }
        if (nights.isEmpty()) return null
        return nights.sumOf { maxOf(0, needMin - it) } to nights.size
    }

    /** Extra minutes of sleep worth adding tonight, or 0. A quarter of what is owed, 15 to 60. */
    fun catchUp(today: LocalDate, days: List<DaySummary>, needMin: Int): Int {
        val debt = debt(today, days, needMin)?.first ?: 0
        val short = days.firstOrNull { it.date == today }?.asleepMin?.let { needMin - it } ?: 0
        if (debt < 120 && short < 60) return 0
        return (maxOf(debt, short) / 4).coerceIn(15, 60)
    }

    /**
     * 100 when bed and wake times are the same every night; 0 when they move by two hours on
     * average. Needs four nights in the last week.
     */
    fun consistency(today: LocalDate, days: List<DaySummary>, zone: ZoneId): Int? {
        val nights = week(today, days).filter { it.bedTime != null && it.wakeTime != null }
        if (nights.size < 4) return null
        // Minutes after noon, so that 23:50 and 00:10 are twenty minutes apart.
        fun spread(minutes: List<Int>): Double {
            val mean = minutes.average()
            return minutes.sumOf { abs(it - mean) } / minutes.size
        }
        fun afterNoon(minuteOfDay: Int) = (minuteOfDay + 720) % 1440
        val bed = nights.map { afterNoon(it.bedTime!!.atZone(zone).toLocalTime().toSecondOfDay() / 60) }
        val wake = nights.map { afterNoon(it.wakeTime!!.atZone(zone).toLocalTime().toSecondOfDay() / 60) }
        return (100 - (spread(bed) + spread(wake)) / 2 / 120 * 100).roundToInt().coerceIn(0, 100)
    }

    /** Your own usual range: mean plus and minus one standard deviation. */
    fun typical(values: List<Int>): Range? {
        if (values.size < TYPICAL_NIGHTS) return null
        val mean = values.average()
        val sd = sqrt(values.sumOf { (it - mean) * (it - mean) } / (values.size - 1))
        return Range(maxOf(0.0, mean - sd), mean + sd)
    }

    private fun week(today: LocalDate, days: List<DaySummary>) =
        days.filter { !it.date.isAfter(today) && it.date.isAfter(today.minusDays(WEEK)) }

    private fun percent(share: Double): Int = (share * 100).roundToInt().coerceIn(0, 100)
}
