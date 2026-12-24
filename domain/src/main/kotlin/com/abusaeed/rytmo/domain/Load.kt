package com.abusaeed.rytmo.domain

import java.time.Duration
import java.time.Instant
import kotlin.math.exp

/**
 * How hard the heart worked in a day, 0..21. A draft, explainable measure.
 *
 * Every minute in heart rate zone n (1..5) is worth n points and
 * load = 21 x (1 - e^(-points / 220)), so each extra point adds less than the one before.
 */
object Load {
    const val SCALE = 21.0
    private const val CURVE = 220.0
    private const val LONGEST_GAP = 300L
    private const val ACTIVE_ZONE = 2
    private const val ACTIVE_MINUTES = 10L

    data class Result(val load: Double, val zoneMinutes: List<Int>)

    /** A stretch with a clearly raised heart rate: probably exercise or heavy work. */
    data class Active(val start: Instant, val end: Instant, val averageHr: Int, val maxHr: Int)

    /** Tanaka estimate. A population average, not a measured maximum. */
    fun maxHeartRate(age: Int): Double? = if (age in 10..100) 208.0 - 0.7 * age else null

    /** 0 below zone 1, else 1..5 in steps of 10% of the maximum, starting at 50%. */
    fun zone(bpm: Double, maxHr: Double): Int {
        val share = bpm / maxHr
        return when {
            share >= 0.9 -> 5
            share >= 0.8 -> 4
            share >= 0.7 -> 3
            share >= 0.6 -> 2
            share >= 0.5 -> 1
            else -> 0
        }
    }

    fun compute(samples: List<Sample>, maxHr: Double): Result? {
        if (samples.isEmpty()) return null
        val sorted = samples.sortedBy { it.time }
        val seconds = LongArray(6)
        sorted.forEachIndexed { i, sample ->
            val next = sorted.getOrNull(i + 1)?.time
            // A reading stands for the time until the next one, but never across a long gap.
            val span = if (next == null) 60L else Duration.between(sample.time, next).seconds.coerceIn(0, LONGEST_GAP)
            seconds[zone(sample.value, maxHr)] += span
        }
        val points = (1..5).sumOf { it * seconds[it] / 60.0 }
        return Result(SCALE * (1 - exp(-points / CURVE)), (1..5).map { (seconds[it] / 60).toInt() })
    }

    fun activePeriods(samples: List<Sample>, maxHr: Double): List<Active> {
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
            if (zone(sample.value, maxHr) < ACTIVE_ZONE) return@forEach
            val last = run.lastOrNull()
            if (last != null && Duration.between(last.time, sample.time).seconds > LONGEST_GAP) close()
            run += sample
        }
        close()
        return result
    }
}
