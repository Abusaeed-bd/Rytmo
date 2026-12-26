package com.abusaeed.rytmo.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.pow
import kotlin.math.roundToInt

/** Cut-offs for adults: BMI as the WHO consultation gave them for Asians (2004), waist as NICE NG246. */
enum class BmiBand { UNDER, LOWER_RISK, RAISED_RISK, HIGH_RISK }

enum class WaistBand { BELOW_HALF, HALF_OR_MORE, HIGH }

enum class Sex { MALE, FEMALE }

/** One weighing, and the smoothed line at that date. */
data class Weighing(val date: LocalDate, val kg: Double, val trend: Double)

object Body {
    const val ADULT = 18
    private const val UNDER = 18.5
    private const val RAISED = 23.0
    private const val HIGH = 27.5

    /** How much of the old average is left after one day. */
    private const val KEEP = 0.9

    fun bmi(kg: Double, heightCm: Float): Double? =
        if (kg <= 0 || heightCm <= 0) null else kg / (heightCm / 100.0).pow(2)

    fun band(bmi: Double): BmiBand {
        // Judged on the figure as shown, to one decimal.
        val shown = (bmi * 10).roundToInt() / 10.0
        return when {
            shown < UNDER -> BmiBand.UNDER
            shown < RAISED -> BmiBand.LOWER_RISK
            shown < HIGH -> BmiBand.RAISED_RISK
            else -> BmiBand.HIGH_RISK
        }
    }

    /** The weights for this height with a BMI from 18.5 up to 23. */
    fun healthyRange(heightCm: Float): Range? {
        if (heightCm <= 0) return null
        val square = (heightCm / 100.0).pow(2)
        return Range(UNDER * square, 22.9 * square)
    }

    /** A goal below the healthy range is not taken. */
    fun goalAllowed(goalKg: Double, heightCm: Float): Boolean =
        healthyRange(heightCm)?.let { goalKg >= it.low - 0.05 && goalKg <= 300 } ?: false

    fun waistRatio(waistCm: Double, heightCm: Float): Double? =
        if (waistCm <= 0 || heightCm <= 0) null else waistCm / heightCm

    fun waistBand(ratio: Double): WaistBand {
        val shown = (ratio * 100).roundToInt() / 100.0
        return when {
            shown < 0.5 -> WaistBand.BELOW_HALF
            shown < 0.6 -> WaistBand.HALF_OR_MORE
            else -> WaistBand.HIGH
        }
    }

    /**
     * One point a day, the last entry of the day counting. The line moves a tenth of the way to a new
     * weight for each day since the one before, so a heavy meal or a late weighing does not jerk it.
     */
    fun history(entries: List<Pair<LocalDate, Double>>): List<Weighing> {
        val daily = entries.groupBy { it.first }.map { (date, list) -> date to list.last().second }.sortedBy { it.first }
        var trend = 0.0
        var last: LocalDate? = null
        return daily.map { (date, kg) ->
            trend = last?.let { trend + (1 - KEEP.pow(ChronoUnit.DAYS.between(it, date).toInt())) * (kg - trend) } ?: kg
            last = date
            Weighing(date, kg, trend)
        }
    }

    /** How the line moved over about the last month; null without a weighing at least 14 days back. */
    fun monthChange(history: List<Weighing>): Double? {
        val latest = history.lastOrNull() ?: return null
        val old = history.lastOrNull { !it.date.isAfter(latest.date.minusDays(30)) }
            ?: history.first().takeIf { !it.date.isAfter(latest.date.minusDays(14)) }
            ?: return null
        return latest.trend - old.trend
    }

    /** Mifflin-St Jeor estimate of the energy used at complete rest in a day. For adults only. */
    fun restingKcal(kg: Double, heightCm: Float, age: Int, sex: Sex): Int? {
        if (age < ADULT || kg <= 0 || heightCm <= 0) return null
        val base = 10 * kg + 6.25 * heightCm - 5 * age
        return (base + if (sex == Sex.MALE) 5 else -161).roundToInt()
    }
}
