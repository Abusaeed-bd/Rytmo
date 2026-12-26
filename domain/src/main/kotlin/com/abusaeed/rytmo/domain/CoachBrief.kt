package com.abusaeed.rytmo.domain

import java.time.LocalDate

/**
 * What the on-phone AI is told about the person before it is asked anything: the last two weeks in
 * a few lines. A figure that is missing is left out, never written as zero.
 */
object CoachBrief {
    private const val DAYS = 14L

    private val RULES = """
        You are a calm, friendly wellness coach inside a health app.
        Answer in the language of the question: Bangla for Bangla or Banglish, English for English.
        Use only the figures below. If something is not there, say you do not have it. Never make up a number.
        You are not a doctor. Do not diagnose and do not advise on medicines. For a worrying symptom, say to see a doctor.
        Keep answers short, with at most three practical suggestions.
    """.trimIndent()

    fun build(
        days: List<DaySummary>,
        today: LocalDate,
        sleepNeedMin: Int,
        stepGoal: Int,
        age: Int,
        habits: Map<LocalDate, Set<String>>,
    ): String {
        val lines = days.filter { it.date > today.minusDays(DAYS) && it.date <= today }
            .sortedByDescending { it.date }
            .mapNotNull { day ->
                val facts = mutableListOf<String>()
                day.asleepMin?.let { facts += "slept ${length(it)}" }
                day.deepMin?.let { facts += "deep ${length(it)}" }
                day.remMin?.let { facts += "REM ${length(it)}" }
                day.hrvMs?.let { facts += "HRV ${Math.round(it)} ms" }
                day.sleepHr?.let { facts += "sleeping heart rate ${Math.round(it)}" }
                day.spo2?.let { facts += "oxygen ${Math.round(it)}%" }
                day.steps?.let { facts += "steps $it" }
                day.load?.let { facts += "load ${Math.round(it)} of 21" }
                (RecoveryScore.compute(day.date, days, sleepNeedMin) as? Recovery.Ready)?.let { facts += "recovery ${it.score}%" }
                habits[day.date]?.filter { it != "none" }?.takeIf { it.isNotEmpty() }
                    ?.let { facts += "noted: " + it.sorted().joinToString(" ").replace('_', ' ') }
                if (facts.isEmpty()) null else "${day.date}${if (day.date == today) " (today)" else ""}: ${facts.joinToString(", ")}"
            }
        val person = listOfNotNull(
            "age $age".takeIf { age > 0 },
            "needs about ${length(sleepNeedMin)} of sleep",
            "step goal $stepGoal",
        ).joinToString(", ")
        val figures = if (lines.isEmpty()) "There are no readings yet." else lines.joinToString("\n")
        return "$RULES\n\nToday is $today. The person: $person.\nTheir recent days, newest first:\n$figures"
    }

    private fun length(minutes: Int) = "${minutes / 60}h ${minutes % 60}m"
}
