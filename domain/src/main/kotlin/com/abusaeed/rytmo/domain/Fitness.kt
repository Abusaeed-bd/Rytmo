package com.abusaeed.rytmo.domain

import java.time.LocalDate

/**
 * A rough estimate of oxygen uptake from two heart rates: 15.3 x maximum / resting
 * (Uth and others, 2004, worked out on trained men). It is not a measurement.
 */
object Fitness {
    const val MIN_NIGHTS = 7
    private const val WINDOW = 28L

    /** For the 28 nights ending on [end]; null without the age or enough nights. */
    fun estimate(end: LocalDate, days: List<DaySummary>, age: Int): Double? {
        val max = Load.maxHeartRate(age) ?: return null
        val rest = days.filter { !it.date.isAfter(end) && it.date.isAfter(end.minusDays(WINDOW)) }
            .mapNotNull { it.sleepHr }.sorted()
        if (rest.size < MIN_NIGHTS) return null
        return 15.3 * max / rest[rest.size / 2]
    }
}

enum class Breath { IN, HOLD_FULL, OUT, HOLD_EMPTY }

/** Seconds for each part of one breath; a part of zero is skipped. */
enum class Pattern4(val inhale: Int, val holdFull: Int, val exhale: Int, val holdEmpty: Int) {
    SLOW(4, 0, 6, 0),
    BOX(4, 4, 4, 4);

    val seconds get() = inhale + holdFull + exhale + holdEmpty
}

/** Where a breath is: [fill] is how full the circle should be, 0..1. */
data class Moment(val breath: Breath, val fill: Float, val secondsLeft: Int)

object Breathing {
    fun at(pattern: Pattern4, elapsedMs: Long): Moment {
        var into = (elapsedMs % (pattern.seconds * 1000L)).toInt()
        val parts = listOf(
            Breath.IN to pattern.inhale,
            Breath.HOLD_FULL to pattern.holdFull,
            Breath.OUT to pattern.exhale,
            Breath.HOLD_EMPTY to pattern.holdEmpty,
        )
        for ((breath, seconds) in parts) {
            val length = seconds * 1000
            if (into < length) {
                val done = into.toFloat() / length
                val fill = when (breath) {
                    Breath.IN -> done
                    Breath.HOLD_FULL -> 1f
                    Breath.OUT -> 1f - done
                    Breath.HOLD_EMPTY -> 0f
                }
                return Moment(breath, fill, (length - into + 999) / 1000)
            }
            into -= length
        }
        return Moment(Breath.IN, 0f, pattern.inhale)
    }
}
