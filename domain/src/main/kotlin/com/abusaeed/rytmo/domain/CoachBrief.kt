package com.abusaeed.rytmo.domain

import java.time.LocalDate

/**
 * What the on-phone AI is told about the person before it is asked anything: the last two weeks in
 * a few lines. A figure that is missing is left out, never written as zero.
 */
object CoachBrief {
    private const val DAYS = 14L
    private val FELT = listOf("very tired", "tired", "okay", "good", "great")

    private val RULES = """
        You are a calm wellness coach inside a health app.
        Write the whole answer in the language of the question: Bangla for Bangla or Banglish, English for English.
        No greeting and no emoji. Start with the answer itself and quote this person's numbers from below.
        Then give at most three short suggestions that follow from those numbers.
        Use only the figures below. Do not work out new ones. If something is not there, say you do not have it.
        You are not a doctor. Do not diagnose and do not advise on medicines. Mention a doctor only if asked about a symptom or illness.

        About Recovery: it is made of HRV against the person's usual (40%), sleeping heart rate against their usual (30%)
        and hours slept against need (30%). Higher HRV, a lower sleeping heart rate and enough sleep raise it.
        Walking more steps does not raise it. What usually helps: more sleep, a regular bed time, an easier day when it is low,
        and less late caffeine, heavy meals and phone at night.
    """.trimIndent()

    fun build(
        days: List<DaySummary>,
        today: LocalDate,
        sleepNeedMin: Int,
        stepGoal: Int,
        age: Int,
        habits: Map<LocalDate, Set<String>>,
        feelings: Map<LocalDate, Int> = emptyMap(),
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
                feelings[day.date]?.let { facts += "said they felt ${FELT.getOrElse(it - 1) { "okay" }}" }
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
        val summary = (listOfNotNull(recovery(days, today, sleepNeedMin)) + week(days, today, sleepNeedMin))
            .joinToString("\n")
        return "$RULES\n\nToday is $today. The person: $person.\n" +
            (if (summary.isEmpty()) "" else "$summary\n") +
            "Their recent days, newest first:\n$figures"
    }

    /** Today's score taken apart, so the model is told what holds it back instead of guessing. */
    private fun recovery(days: List<DaySummary>, today: LocalDate, need: Int): String? {
        val ready = RecoveryScore.compute(today, days, need) as? Recovery.Ready ?: return null
        fun against(value: Double, usual: Baseline): String {
            val gap = (value - usual.mean) / usual.sd
            val where = if (gap > 0.5) "higher than" else if (gap < -0.5) "lower than" else "close to"
            return "${Math.round(value)}, $where the usual ${Math.round(usual.mean)}"
        }
        val short = ready.needMin - ready.asleepMin
        val parts = listOf(
            "HRV ${against(ready.hrvMs, ready.hrvBaseline)} (scores ${ready.hrvPart} of 100)",
            "sleeping heart rate ${against(ready.sleepHr, ready.sleepHrBaseline)} (scores ${ready.sleepHrPart} of 100)",
            "slept ${length(ready.asleepMin)}, " +
                (if (short > 0) "${length(short)} less than needed" else "as much as needed") +
                " (scores ${ready.sleepPart} of 100)",
        )
        val weakest = listOf(
            "HRV" to ready.hrvPart, "sleeping heart rate" to ready.sleepHrPart, "sleep length" to ready.sleepPart,
        ).minBy { it.second }.first
        return "Recovery today is ${ready.score} of 100: ${parts.joinToString("; ")}. The weakest part is $weakest."
    }

    /** The week added up here, because a small model is poor at arithmetic. */
    private fun week(days: List<DaySummary>, today: LocalDate, need: Int): List<String> {
        val recent = days.filter { it.date > today.minusDays(7) && it.date <= today }
        val nights = recent.mapNotNull { day -> day.asleepMin?.let { day.date to it } }
        val lines = mutableListOf<String>()
        if (nights.size >= 2) {
            val shortest = nights.minBy { it.second }
            val longest = nights.maxBy { it.second }
            lines += "Last 7 days of sleep: average ${length(nights.map { it.second }.average().toInt())} over " +
                "${nights.size} nights; shortest ${length(shortest.second)} on ${shortest.first}; " +
                "longest ${length(longest.second)} on ${longest.first}; " +
                "${nights.count { it.second < need }} nights were under the need."
        }
        val others = listOfNotNull(
            recent.mapNotNull { it.hrvMs }.takeIf { it.size >= 2 }?.let { "HRV ${Math.round(it.average())} ms" },
            recent.mapNotNull { it.sleepHr }.takeIf { it.size >= 2 }?.let { "sleeping heart rate ${Math.round(it.average())}" },
            recent.mapNotNull { it.steps }.takeIf { it.size >= 2 }?.let { "steps ${Math.round(it.average())}" },
        )
        if (others.isNotEmpty()) lines += "Last 7 days on average: ${others.joinToString(", ")}."
        return lines
    }

    private fun length(minutes: Int) = "${minutes / 60}h ${minutes % 60}m"
}
