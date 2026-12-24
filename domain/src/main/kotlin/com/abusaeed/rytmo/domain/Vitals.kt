package com.abusaeed.rytmo.domain

import java.time.LocalDate
import kotlin.math.sqrt

enum class VitalStatus { IN_RANGE, ABOVE, BELOW, LEARNING, MISSING }

data class Vital(val value: Double?, val range: Range?, val status: VitalStatus, val nights: Int)

/** Compares last night with your own usual range. It says nothing about disease. */
object HealthMonitor {
    const val MIN_NIGHTS = 7
    private const val WIDTH = 1.5

    fun check(today: LocalDate, days: List<DaySummary>, minSpread: Double, pick: (DaySummary) -> Double?): Vital {
        val history = days
            .filter { it.date.isBefore(today) && !it.date.isBefore(today.minusDays(RecoveryScore.WINDOW_DAYS)) }
            .mapNotNull(pick)
        val value = days.firstOrNull { it.date == today }?.let(pick)
        val range = if (history.size < MIN_NIGHTS) {
            null
        } else {
            val mean = history.average()
            val sd = sqrt(history.sumOf { (it - mean) * (it - mean) } / (history.size - 1))
            val half = WIDTH * maxOf(sd, minSpread)
            Range(mean - half, mean + half)
        }
        val status = when {
            value == null -> VitalStatus.MISSING
            range == null -> VitalStatus.LEARNING
            value > range.high -> VitalStatus.ABOVE
            value < range.low -> VitalStatus.BELOW
            else -> VitalStatus.IN_RANGE
        }
        return Vital(value, range, status, history.size)
    }
}
