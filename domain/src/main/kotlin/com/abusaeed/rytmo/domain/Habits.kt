package com.abusaeed.rytmo.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

enum class Metric(val smallestChange: Double) { HRV(3.0), SLEEP_HR(2.0), ASLEEP(20.0) }

/** How the nights after days with a habit differed from the nights after days without it. */
data class Effect(val tag: String, val metric: Metric, val with: Double, val without: Double, val daysWith: Int, val daysWithout: Int)

object Habits {
    /** Ticked for a day on which none of the habits happened, so it can be compared. */
    const val NONE = "none"
    val TAGS = listOf("caffeine", "heavy_meal", "late_screen", "stress", "nap", "exercise", "sick")
    const val MIN_DAYS = 4

    private fun value(day: DaySummary, metric: Metric): Double? = when (metric) {
        Metric.HRV -> day.hrvMs
        Metric.SLEEP_HR -> day.sleepHr
        Metric.ASLEEP -> day.asleepMin?.toDouble()
    }

    /**
     * Only days with something ticked are counted, because an empty day may simply not have been
     * filled in. A habit on one day is compared with the night that ends the next morning.
     * This shows what goes together, not what causes what.
     */
    fun effects(journal: Map<LocalDate, Set<String>>, days: List<DaySummary>): List<Effect> {
        val byDate = days.associateBy { it.date }
        val filled = journal.filterValues { it.isNotEmpty() }
        return TAGS.flatMap { tag ->
            Metric.entries.mapNotNull { metric ->
                fun nights(had: Boolean) = filled.filterValues { (tag in it) == had }.keys
                    .mapNotNull { byDate[it.plusDays(1)]?.let { night -> value(night, metric) } }
                val with = nights(true)
                val without = nights(false)
                if (with.size < MIN_DAYS || without.size < MIN_DAYS) return@mapNotNull null
                if (abs(with.average() - without.average()) < metric.smallestChange) return@mapNotNull null
                Effect(tag, metric, with.average(), without.average(), with.size, without.size)
            }
        }
    }
}

data class CycleEstimate(val dayOfCycle: Int, val usualLength: Int, val nextStart: LocalDate, val measured: Boolean)

object Cycle {
    private const val USUAL = 28

    /** A calendar estimate from recorded period start dates. It is not for contraception. */
    fun estimate(starts: List<LocalDate>, today: LocalDate): CycleEstimate? {
        val sorted = starts.filter { !it.isAfter(today) }.distinct().sorted()
        val last = sorted.lastOrNull() ?: return null
        val gaps = sorted.zipWithNext { a, b -> ChronoUnit.DAYS.between(a, b).toInt() }
            .filter { it in 15..60 }
            .takeLast(6)
        val length = if (gaps.isEmpty()) USUAL else gaps.average().roundToInt()
        return CycleEstimate(
            ChronoUnit.DAYS.between(last, today).toInt() + 1,
            length,
            last.plusDays(length.toLong()),
            gaps.isNotEmpty(),
        )
    }
}
