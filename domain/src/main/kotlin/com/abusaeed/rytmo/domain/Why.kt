package com.abusaeed.rytmo.domain

import java.time.LocalDate
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Goes up whenever a score is worked out differently, so that an exported figure can be traced. */
object Formula {
    const val VERSION = 1
}

/** What one input gave to a score: [got] points out of [most]. */
data class Points(val input: Input, val got: Int, val most: Int) {
    val lost: Int get() = most - got
}

enum class Confidence { GOOD, FAIR, LOW }

enum class Trend { HIGHER, STEADY, LOWER }

/** The last 7 days of HRV beside the 28 days before them. */
data class HrvTrend(val recent: Int, val before: Int, val trend: Trend)

data class RecoveryWhy(
    val points: List<Points>,
    /** The input that cost the most points. */
    val biggest: Input,
    /** The score had the full sleep need been met, everything else unchanged. Null if it was. */
    val withFullSleep: Int?,
    /** Today's score minus yesterday's, and the input that moved it most. */
    val sinceYesterday: Int?,
    val movedBy: Input?,
)

object Why {
    private val WEIGHT = mapOf(Input.HRV to 0.4, Input.SLEEP_HR to 0.3, Input.SLEEP to 0.3)

    private fun part(ready: Recovery.Ready, input: Input) = when (input) {
        Input.HRV -> ready.hrvPart
        Input.SLEEP_HR -> ready.sleepHrPart
        Input.SLEEP -> ready.sleepPart
    }

    fun recovery(today: LocalDate, days: List<DaySummary>, needMin: Int): RecoveryWhy? {
        val ready = RecoveryScore.compute(today, days, needMin) as? Recovery.Ready ?: return null
        val points = Input.entries.map {
            val weight = WEIGHT.getValue(it)
            Points(it, (part(ready, it) * weight).roundToInt(), (100 * weight).roundToInt())
        }
        val full = if (ready.sleepPart >= 100) {
            null
        } else {
            (0.4 * ready.hrvPart + 0.3 * ready.sleepHrPart + 30).roundToInt()
        }
        val before = RecoveryScore.compute(today.minusDays(1), days, needMin) as? Recovery.Ready
        val moved = before?.let { old ->
            Input.entries.maxBy { kotlin.math.abs((part(ready, it) - part(old, it)) * WEIGHT.getValue(it)) }
        }
        return RecoveryWhy(
            points, points.maxBy { it.lost }.input, full,
            before?.let { ready.score - it.score }, moved.takeIf { before != null && before.score != ready.score },
        )
    }

    /** How much to lean on today's score: by the nights it is compared with and last night's readings. */
    fun confidence(usualNights: Int, hrvReadings: Int?): Confidence = when {
        hrvReadings != null && hrvReadings < 3 -> Confidence.LOW
        usualNights < 21 -> Confidence.FAIR
        else -> Confidence.GOOD
    }

    fun hrvTrend(today: LocalDate, days: List<DaySummary>): HrvTrend? {
        val week = days.filter { it.date > today.minusDays(7) && it.date <= today }.mapNotNull { it.hrvMs }
        val earlier = days.filter { it.date > today.minusDays(35) && it.date <= today.minusDays(7) }
            .mapNotNull { it.hrvMs }
        if (week.size < 4 || earlier.size < 14) return null
        val recent = week.average()
        val usual = earlier.average()
        val spread = maxOf(3.0, sqrt(earlier.sumOf { (it - usual) * (it - usual) } / (earlier.size - 1)))
        val trend = when {
            recent - usual > 0.5 * spread -> Trend.HIGHER
            usual - recent > 0.5 * spread -> Trend.LOWER
            else -> Trend.STEADY
        }
        return HrvTrend(recent.roundToInt(), usual.roundToInt(), trend)
    }
}
