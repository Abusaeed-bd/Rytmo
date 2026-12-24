package com.abusaeed.rytmo.domain

import java.time.LocalDate

/** Kinds of advice. Safety advice is shown even if it was rated unhelpful before. */
enum class AdviceKind(val safety: Boolean = false) {
    KEEPS_OFF(safety = true),
    SIGNALS_OFF(safety = true),
    REST_DAY,
    EASY_DAY,
    PUSH_DAY,
    EARLIER_BED,
    HABIT,
    WEAR_AT_NIGHT,
}

data class Advice(val kind: AdviceKind, val minutes: Int? = null, val effect: Effect? = null)

/** Something to ask about yesterday. [because] is set when last night looked unusual. */
data class Question(val about: LocalDate, val because: Boolean)

data class Rating(val helped: Int, val notHelped: Int)

/**
 * A small rule-based coach that runs on the phone. It only uses the user's own numbers and
 * answers, and it does not diagnose anything.
 */
object Coach {
    private const val DEBT_WORTH_MENTIONING = 120
    private const val UNHELPFUL_LIMIT = 3
    private const val MOST = 3

    private fun unusual(date: LocalDate, days: List<DaySummary>): Pair<Boolean, Boolean> {
        val heart = HealthMonitor.check(date, days, 2.0) { it.sleepHr }.status == VitalStatus.ABOVE
        val variability = HealthMonitor.check(date, days, 3.0) { it.hrvMs }.status == VitalStatus.BELOW
        return heart to variability
    }

    fun question(today: LocalDate, days: List<DaySummary>, journal: Map<LocalDate, Set<String>>): Question? {
        val yesterday = today.minusDays(1)
        if (journal[yesterday].orEmpty().isNotEmpty()) return null
        if (days.none { it.date == today }) return null
        val (heart, variability) = unusual(today, days)
        return Question(yesterday, heart || variability)
    }

    fun advise(
        today: LocalDate,
        days: List<DaySummary>,
        needMin: Int,
        journal: Map<LocalDate, Set<String>>,
        ratings: Map<AdviceKind, Rating> = emptyMap(),
    ): List<Advice> {
        val result = mutableListOf<Advice>()
        val day = days.firstOrNull { it.date == today }
        val (heart, variability) = unusual(today, days)

        val offForDays = (0L..2L).all {
            val (h, v) = unusual(today.minusDays(it), days)
            h || v
        }
        if (offForDays) result += Advice(AdviceKind.KEEPS_OFF)
        else if (heart && variability) result += Advice(AdviceKind.SIGNALS_OFF)

        when (val recovery = RecoveryScore.compute(today, days, needMin)) {
            is Recovery.Ready -> result += Advice(
                when (recovery.band) {
                    Band.LOW -> AdviceKind.REST_DAY
                    Band.MODERATE -> AdviceKind.EASY_DAY
                    Band.GOOD -> AdviceKind.PUSH_DAY
                },
            )
            is Recovery.Missing -> result += Advice(AdviceKind.WEAR_AT_NIGHT)
            is Recovery.Calibrating -> if (day?.asleepMin == null) result += Advice(AdviceKind.WEAR_AT_NIGHT)
        }

        val debt = SleepAnalysis.debt(today, days, needMin)?.first ?: 0
        val short = day?.asleepMin?.let { needMin - it } ?: 0
        if (debt >= DEBT_WORTH_MENTIONING || short >= 60) {
            // Catch up gently: a quarter of what is owed, between 15 and 60 minutes.
            result += Advice(AdviceKind.EARLIER_BED, minutes = (maxOf(debt, short) / 4).coerceIn(15, 60))
        }

        Habits.effects(journal, days)
            .firstOrNull { (it.metric == Metric.SLEEP_HR) == (it.with > it.without) && it.tag != "sick" }
            ?.let { result += Advice(AdviceKind.HABIT, effect = it) }

        return result
            .filter { advice ->
                val rating = ratings[advice.kind]
                advice.kind.safety || rating == null ||
                    rating.notHelped < UNHELPFUL_LIMIT || rating.notHelped <= rating.helped
            }
            .take(MOST)
    }
}
