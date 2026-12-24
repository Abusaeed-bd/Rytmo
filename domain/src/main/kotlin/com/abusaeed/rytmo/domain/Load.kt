package com.abusaeed.rytmo.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlin.math.exp

/**
 * How hard the heart worked in a day, 0..21. A draft, explainable measure.
 *
 * Zones use the heart rate reserve: how far a reading is from the sleeping heart rate towards
 * the estimated maximum. Sitting and light movement earn nothing, harder zones earn more per
 * minute, and load = 21 x (1 - e^(-points / 220)) so each extra point adds less than the one before.
 */
object Load {
    const val SCALE = 21.0
    private const val CURVE = 220.0
    private const val LONGEST_GAP = 300L
    private const val ACTIVE_ZONE = 2
    private const val ACTIVE_MINUTES = 10L

    /** Where zones 1..5 start, as a share of the reserve. */
    private val STARTS = doubleArrayOf(0.30, 0.40, 0.55, 0.70, 0.85)

    /** Points for one minute in zones 0..5. */
    private val POINTS = doubleArrayOf(0.0, 0.5, 1.0, 2.5, 4.0, 6.0)

    data class Result(val load: Double, val zoneMinutes: List<Int>)

    /** A stretch with a clearly raised heart rate: probably exercise or heavy work. */
    data class Active(val start: Instant, val end: Instant, val averageHr: Int, val maxHr: Int)

    /** Tanaka estimate. A population average, not a measured maximum. */
    fun maxHeartRate(age: Int): Double? = if (age in 10..100) 208.0 - 0.7 * age else null

    /** The sleeping heart rate of that night, else the usual one. Null if no night was ever recorded. */
    fun restingHeartRate(days: List<DaySummary>, date: LocalDate): Double? {
        days.firstOrNull { it.date == date }?.sleepHr?.let { return it }
        val known = days.mapNotNull { it.sleepHr }.sorted()
        return known.getOrNull(known.size / 2)
    }

    /** Heart rate at which [zone] (1..5) starts. */
    fun lowerBound(zone: Int, maxHr: Double, restHr: Double): Double = restHr + STARTS[zone - 1] * (maxHr - restHr)

    /** 0 below zone 1, else 1..5. */
    fun zone(bpm: Double, maxHr: Double, restHr: Double): Int =
        (5 downTo 1).firstOrNull { bpm >= lowerBound(it, maxHr, restHr) } ?: 0

    fun compute(samples: List<Sample>, maxHr: Double, restHr: Double): Result? {
        if (samples.isEmpty() || restHr >= maxHr) return null
        val sorted = samples.sortedBy { it.time }
        val seconds = LongArray(6)
        sorted.forEachIndexed { i, sample ->
            val next = sorted.getOrNull(i + 1)?.time
            // A reading stands for the time until the next one, but never across a long gap.
            val span = if (next == null) 60L else Duration.between(sample.time, next).seconds.coerceIn(0, LONGEST_GAP)
            seconds[zone(sample.value, maxHr, restHr)] += span
        }
        val points = (1..5).sumOf { POINTS[it] * seconds[it] / 60.0 }
        return Result(SCALE * (1 - exp(-points / CURVE)), (1..5).map { (seconds[it] / 60).toInt() })
    }

    fun activePeriods(samples: List<Sample>, maxHr: Double, restHr: Double): List<Active> {
        val result = mutableListOf<Active>()
        val run = mutableListOf<Sample>()
        fun close() {
            if (run.isNotEmpty() && Duration.between(run.first().time, run.last().time).toMinutes() >= ACTIVE_MINUTES) {
                result += Active(
                    run.first().time,
                    run.last().time,
                    run.map { it.value }.average().toInt(),
                    run.maxOf { it.value }.toInt(),
                )
            }
            run.clear()
        }
        samples.sortedBy { it.time }.forEach { sample ->
            if (zone(sample.value, maxHr, restHr) < ACTIVE_ZONE) return@forEach
            val last = run.lastOrNull()
            if (last != null && Duration.between(last.time, sample.time).seconds > LONGEST_GAP) close()
            run += sample
        }
        close()
        return result
    }
}
