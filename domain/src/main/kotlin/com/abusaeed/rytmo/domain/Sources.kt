package com.abusaeed.rytmo.domain

/**
 * Different apps write the same kind of data to Health Connect. Adding them up would
 * count things twice, so exactly one source is used per metric per day.
 */
object Sources {
    const val KSTYLE = "com.kieslect.fashion"
    const val GOOGLE_FIT = "com.google.android.apps.fitness"

    /**
     * Kstyle (the band) if it has data, otherwise the source with the most records.
     *
     * What Rytmo reads from the band itself is the same device's data as Kstyle's, so the two are one
     * source: Kstyle's readings, plus the band's for the minutes Kstyle has not written yet.
     */
    fun preferred(samples: List<Sample>): List<Sample> {
        val band = samples.filter { it.source == Biokoop.SOURCE }
        if (band.isEmpty()) return pick(samples, { it.source }) { it.size.toDouble() }
        val kstyle = samples.filter { it.source == KSTYLE }
        val written = kstyle.map { it.time.epochSecond / 60 }.toSet()
        return (kstyle + band.filter { it.time.epochSecond / 60 !in written }).sortedBy { it.time }
    }

    /** For totals such as steps: Kstyle, otherwise the source with the largest total. */
    fun preferredTotal(samples: List<Sample>): List<Sample> =
        pick(samples, { it.source }) { list -> list.sumOf { it.value } }

    /** Where the band and Kstyle both have a sleep, the longer record of it is used. */
    fun preferredSleep(sessions: List<SleepSession>): List<SleepSession> {
        if (sessions.none { it.source == Biokoop.SOURCE }) return pick(sessions, { it.source }) { it.size.toDouble() }
        val kept = mutableListOf<SleepSession>()
        sessions.filter { it.source == Biokoop.SOURCE || it.source == KSTYLE }
            .sortedWith(compareByDescending<SleepSession> { it.end.epochSecond - it.start.epochSecond }.thenBy { it.source != KSTYLE })
            .forEach { session ->
                if (kept.none { it.start.isBefore(session.end) && session.start.isBefore(it.end) }) kept += session
            }
        return kept.sortedBy { it.start }
    }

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
