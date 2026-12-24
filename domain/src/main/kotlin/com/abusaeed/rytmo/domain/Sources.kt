package com.abusaeed.rytmo.domain

/**
 * Different apps write the same kind of data to Health Connect. Adding them up would
 * count things twice, so exactly one source is used per metric per day.
 */
object Sources {
    const val KSTYLE = "com.kieslect.fashion"
    const val GOOGLE_FIT = "com.google.android.apps.fitness"

    /** Kstyle (the band) if it has data, otherwise the source with the most records. */
    fun preferred(samples: List<Sample>): List<Sample> =
        pick(samples, { it.source }) { it.size.toDouble() }

    /** For totals such as steps: Kstyle, otherwise the source with the largest total. */
    fun preferredTotal(samples: List<Sample>): List<Sample> =
        pick(samples, { it.source }) { list -> list.sumOf { it.value } }

    fun preferredSleep(sessions: List<SleepSession>): List<SleepSession> =
        pick(sessions, { it.source }) { it.size.toDouble() }

    private fun <T> pick(items: List<T>, source: (T) -> String, weight: (List<T>) -> Double): List<T> {
        val bySource = items.groupBy(source)
        bySource[KSTYLE]?.let { return it }
        return bySource.entries
            .sortedBy { it.key }
            .maxByOrNull { weight(it.value) }
            ?.value
            .orEmpty()
    }
}
