package com.abusaeed.rytmo.domain

import java.time.LocalDate
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class Baseline(val mean: Double, val sd: Double, val count: Int)

enum class Band { GOOD, MODERATE, LOW }

enum class Input { HRV, RESTING_HR, SLEEP }

sealed interface Recovery {
    data class Ready(
        val score: Int,
        val band: Band,
        val hrvMs: Double,
        val restingHr: Double,
        val asleepMin: Int,
        val needMin: Int,
        val hrvBaseline: Baseline,
        val restingBaseline: Baseline,
        val hrvPart: Int,
        val restingPart: Int,
        val sleepPart: Int,
    ) : Recovery

    data class Calibrating(val nights: Int, val required: Int) : Recovery

    data class Missing(val inputs: Set<Input>) : Recovery
}

/**
 * Draft, fully explainable score. It is not a medical measure.
 *
 * score = 40% HRV part + 30% resting HR part + 30% sleep part, where
 *   HRV part     = 50 + 25 x (today - usual) / spread
 *   resting part = 50 + 25 x (usual - today) / spread
 *   sleep part   = asleep / need x 100
 * Every part is limited to 0..100. "Usual" and "spread" are the mean and standard
 * deviation of the previous 28 days; at least 14 of them are needed.
 */
object RecoveryScore {
    const val REQUIRED_NIGHTS = 14
    const val WINDOW_DAYS = 28L
    const val SLEEP_NEED_MIN = 480
    private const val HRV_MIN_SPREAD = 3.0
    private const val RESTING_MIN_SPREAD = 2.0

    fun compute(today: LocalDate, days: List<DaySummary>, needMin: Int = SLEEP_NEED_MIN): Recovery {
        val history = days.filter { it.date.isBefore(today) && !it.date.isBefore(today.minusDays(WINDOW_DAYS)) }
        val hrvBase = baseline(history.mapNotNull { it.hrvMs }, HRV_MIN_SPREAD)
        val restingBase = baseline(history.mapNotNull { it.restingHr }, RESTING_MIN_SPREAD)
        val nights = minOf(hrvBase?.count ?: 0, restingBase?.count ?: 0)
        if (hrvBase == null || restingBase == null || nights < REQUIRED_NIGHTS) {
            return Recovery.Calibrating(nights, REQUIRED_NIGHTS)
        }

        val day = days.firstOrNull { it.date == today }
        val hrv = day?.hrvMs
        val resting = day?.restingHr
        val asleep = day?.asleepMin
        if (hrv == null || resting == null || asleep == null) {
            return Recovery.Missing(
                buildSet {
                    if (hrv == null) add(Input.HRV)
                    if (resting == null) add(Input.RESTING_HR)
                    if (asleep == null) add(Input.SLEEP)
                },
            )
        }

        val hrvPart = part(50 + (hrv - hrvBase.mean) / hrvBase.sd * 25)
        val restingPart = part(50 + (restingBase.mean - resting) / restingBase.sd * 25)
        val sleepPart = part(asleep.toDouble() / needMin * 100)
        val score = (0.4 * hrvPart + 0.3 * restingPart + 0.3 * sleepPart).roundToInt()
        val band = when {
            score >= 67 -> Band.GOOD
            score >= 34 -> Band.MODERATE
            else -> Band.LOW
        }
        return Recovery.Ready(
            score, band, hrv, resting, asleep, needMin,
            hrvBase, restingBase, hrvPart, restingPart, sleepPart,
        )
    }

    private fun part(value: Double): Int = value.coerceIn(0.0, 100.0).roundToInt()

    private fun baseline(values: List<Double>, minSpread: Double): Baseline? {
        if (values.size < 2) return null
        val mean = values.average()
        val sd = sqrt(values.sumOf { (it - mean) * (it - mean) } / (values.size - 1))
        return Baseline(mean, maxOf(sd, minSpread), values.size)
    }
}
