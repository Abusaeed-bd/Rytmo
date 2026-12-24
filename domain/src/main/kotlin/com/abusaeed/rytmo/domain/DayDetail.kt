package com.abusaeed.rytmo.domain

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

data class HourHeartRate(val hour: Int, val average: Int, val min: Int, val max: Int)

object DayDetail {
    private const val DRAIN_PER_BPM_HOUR = 0.12
    private const val LONGEST_GAP = 900L

    fun hourly(samples: List<Sample>, zone: ZoneId): List<HourHeartRate> =
        samples.groupBy { it.time.atZone(zone).hour }.toSortedMap().map { (hour, list) ->
            val values = list.map { it.value }
            HourHeartRate(hour, values.average().roundToInt(), values.min().roundToInt(), values.max().roundToInt())
        }

    /**
     * Draft energy estimate. It starts from the morning scores and drains while awake, faster
     * the further the heart rate is above its sleeping level.
     */
    fun energy(start: Int, sleepHr: Double, wake: Instant, samples: List<Sample>): List<Pair<Instant, Int>> {
        var level = start.toDouble()
        val awake = samples.filter { it.time.isAfter(wake) }.sortedBy { it.time }
        val points = mutableListOf(wake to start)
        awake.zipWithNext().forEach { (a, b) ->
            val hours = Duration.between(a.time, b.time).seconds.coerceIn(0, LONGEST_GAP) / 3600.0
            level = (level - DRAIN_PER_BPM_HOUR * maxOf(0.0, a.value - sleepHr) * hours).coerceAtLeast(0.0)
            points += b.time to level.roundToInt()
        }
        return points
    }
}
