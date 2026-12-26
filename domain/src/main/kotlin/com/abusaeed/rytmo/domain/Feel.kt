package com.abusaeed.rytmo.domain

import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * The person's own word for how they feel, 1 (very tired) to 5 (great). It is kept beside the
 * scores to show whether they agree; it never changes a score.
 */
object Feel {
    const val TYPE = "feel"
    const val REQUIRED_DAYS = 14
    private const val GROUP = 3

    enum class Verdict { AGREES, DISAGREES, SAME, NEEDS_BOTH }

    data class Agreement(
        /** Days that have both a rating and a Recovery score. */
        val days: Int,
        val goodDays: Int,
        val lowDays: Int,
        /** Average Recovery on days rated 4 or 5, and on days rated 1 or 2. */
        val goodRecovery: Int?,
        val lowRecovery: Int?,
        val verdict: Verdict?,
    )

    fun agreement(ratings: Map<LocalDate, Int>, days: List<DaySummary>, needMin: Int): Agreement {
        val both = ratings.mapNotNull { (date, rating) ->
            (RecoveryScore.compute(date, days, needMin) as? Recovery.Ready)?.let { rating to it.score }
        }
        val good = both.filter { it.first >= 4 }.map { it.second }
        val low = both.filter { it.first <= 2 }.map { it.second }
        fun average(list: List<Int>) = if (list.size >= GROUP) list.average().roundToInt() else null
        val goodAverage = average(good)
        val lowAverage = average(low)
        val verdict = when {
            both.size < REQUIRED_DAYS -> null
            goodAverage == null || lowAverage == null -> Verdict.NEEDS_BOTH
            goodAverage - lowAverage >= 8 -> Verdict.AGREES
            lowAverage - goodAverage >= 8 -> Verdict.DISAGREES
            else -> Verdict.SAME
        }
        return Agreement(both.size, good.size, low.size, goodAverage, lowAverage, verdict)
    }
}
