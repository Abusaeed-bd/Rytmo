package com.abusaeed.rytmo.domain

import java.time.LocalDate

/** What can be asked about. */
enum class Topic { SLEEP, DEEP, REM, RECOVERY, HRV, HEART, SPO2, STEPS, CALORIES, LOAD, STRESS, WATER, WEIGHT }

/** BEST and WORST depend on the topic: a low heart rate is good, a low step count is not. */
enum class Wanted { VALUE, AVERAGE, TOTAL, HIGHEST, LOWEST, BEST, WORST, COMPARE }

data class AskQuery(val topic: Topic, val wanted: Wanted, val from: LocalDate, val to: LocalDate)

data class AskAnswer(
    val question: AskQuery,
    /** HIGHEST or LOWEST once BEST and WORST are settled. */
    val wanted: Wanted,
    val value: Double?,
    /** The day of a highest or lowest value. */
    val on: LocalDate?,
    /** How many days in the stretch had anything to go on. */
    val days: Int,
    /** The average of the stretch just before, when comparing. */
    val before: Double?,
)

/**
 * Reads a limited set of questions in Bangla, Banglish or English, without any network or model.
 * It only recognises words; anything it does not recognise gets no answer rather than a guess.
 */
object Ask {
    fun parse(text: String, today: LocalDate): AskQuery? {
        val clean = text.lowercase().map { c -> if (c in '০'..'৯') '0' + (c - '০') else c }.joinToString("")
            // য় and ড় can each be typed two ways.
            .replace("\u09AF\u09BC", "\u09DF").replace("\u09A1\u09BC", "\u09DC")
        val words = clean.split(Regex("[\\s,.?!;:।()\"'/-]+")).filter { it.isNotEmpty() }
        val line = words.joinToString(" ")

        fun starts(vararg any: String) = words.any { word -> any.any { word.startsWith(plain(it)) } }
        fun whole(vararg any: String) = words.any { it in any }
        fun has(vararg any: String) = any.any { plain(it) in line }

        val topic = when {
            has("গভীর ঘুম", "ডিপ", "deep", "gobhir ghum") -> Topic.DEEP
            starts("রেম") || whole("rem") -> Topic.REM
            has("hrv", "এইচআরভি", "variability", "ভেরিয়েবিলিটি") -> Topic.HRV
            has("রিকভারি", "রিকোভারি", "recovery") -> Topic.RECOVERY
            has("হার্ট", "হৃদ", "heart", "পালস", "pulse") -> Topic.HEART
            has("অক্সিজেন", "oxygen", "spo2") -> Topic.SPO2
            has("পদক্ষেপ", "স্টেপ", "কদম", "হেঁটে", "হাঁটল", "হেটে", "step", "kodom", "walked") -> Topic.STEPS
            has("ক্যালরি", "ক্যালোরি", "calorie") -> Topic.CALORIES
            has("স্ট্রেস", "stress", "মানসিক চাপ") || whole("চাপ", "চাপের") -> Topic.STRESS
            has("পরিশ্রম", "workload") || whole("লোড", "load") -> Topic.LOAD
            starts("পানি", "water") || whole("জল", "pani") -> Topic.WATER
            has("ওজন", "weight", "ojon") -> Topic.WEIGHT
            has("ঘুম", "sleep", "slept", "ghum") -> Topic.SLEEP
            else -> return null
        }

        val best = starts("ভালো", "ভাল", "best") || whole("valo", "bhalo")
        val worst = starts("খারাপ", "worst") || whole("kharap")
        val most = has("সবচেয়ে", "সব থেকে", "সবথেকে", "সর্বোচ্চ", "highest", "maximum", "sobcheye") || whole("most", "max")
        val least = has("সর্বনিম্ন", "lowest", "minimum") || whole("least", "min")
        val fewer = whole("কম", "kom", "less", "fewest")
        val wanted = when {
            starts("তুলনা", "compare", "বেড়েছে", "কমেছে", "বেড়েছি", "কমেছি") -> Wanted.COMPARE
            worst && (most || has("কবে", "কোন দিন", "which day", "when")) -> Wanted.WORST
            best && (most || has("কবে", "কোন দিন", "which day", "when")) -> Wanted.BEST
            least || (most && fewer) -> Wanted.LOWEST
            most -> Wanted.HIGHEST
            starts("গড়", "average") || whole("avg", "gor") -> Wanted.AVERAGE
            starts("মোট", "total") || whole("mot") -> Wanted.TOTAL
            else -> Wanted.VALUE
        }

        val night = has("রাত", "night", "rate ", "raate")
        val count = Regex("(\\d{1,3}) ?(দিন|day|din)").find(line)
        val ago = Regex("(\\d{1,3}) ?(দিন আগ|days? ago|din ag)").find(line)
        val lastWeek = has("গত সপ্তাহ", "আগের সপ্তাহ", "last week", "goto shoptah", "gato soptah")
        val week = has("সপ্তাহ", "সাত দিন", "week", "shoptah", "soptah")
        val lastMonth = has("মাস", "month", "mash")
        val yesterday = starts("গতকাল", "কাল", "yesterday") || whole("gotokal", "kal", "kalke")
        val lastNight = night && (yesterday || has("গত রাত", "last night", "goto rat"))
        val todayWord = starts("আজ", "today") || whole("aj", "ajke")

        var from = today
        var to = today
        var named = true
        when {
            ago != null -> {
                from = today.minusDays(ago.groupValues[1].toLong().coerceAtMost(400))
                to = from
            }
            count != null -> from = today.minusDays(count.groupValues[1].toLong().coerceIn(1, 400) - 1)
            lastWeek -> {
                to = today.minusDays(7)
                from = to.minusDays(6)
            }
            week -> from = today.minusDays(6)
            lastMonth -> from = today.minusDays(29)
            // Last night's sleep is filed under the day of waking.
            lastNight -> Unit
            yesterday -> {
                from = today.minusDays(1)
                to = from
            }
            todayWord || night -> Unit
            else -> named = false
        }
        if (!named) {
            when (wanted) {
                Wanted.HIGHEST, Wanted.LOWEST, Wanted.BEST, Wanted.WORST -> from = today.minusDays(29)
                Wanted.AVERAGE, Wanted.TOTAL, Wanted.COMPARE -> from = today.minusDays(6)
                Wanted.VALUE -> Unit
            }
        } else if (wanted == Wanted.COMPARE && from == to) {
            // One day is compared with the day before it.
        } else if (wanted == Wanted.COMPARE && lastWeek) {
            // "Compared with last week" means this week against it.
            from = today.minusDays(6)
            to = today
        }
        return AskQuery(topic, wanted, from, to)
    }

    private fun plain(text: String) = text.replace("\u09AF\u09BC", "\u09DF").replace("\u09A1\u09BC", "\u09DC")

    private val LOWER_IS_BETTER = setOf(Topic.HEART, Topic.STRESS)

    /** [series] holds one figure for each day that has one. Days without are never counted as zero. */
    fun answer(question: AskQuery, series: Map<LocalDate, Double>): AskAnswer {
        fun within(from: LocalDate, to: LocalDate) = series.filterKeys { it >= from && it <= to }
        val found = within(question.from, question.to)
        val wanted = when (question.wanted) {
            Wanted.BEST -> if (question.topic in LOWER_IS_BETTER) Wanted.LOWEST else Wanted.HIGHEST
            Wanted.WORST -> if (question.topic in LOWER_IS_BETTER) Wanted.HIGHEST else Wanted.LOWEST
            else -> question.wanted
        }
        var on: LocalDate? = null
        var before: Double? = null
        val value = if (found.isEmpty()) {
            null
        } else {
            when (wanted) {
                Wanted.HIGHEST -> found.maxBy { it.value }.also { on = it.key }.value
                Wanted.LOWEST -> found.minBy { it.value }.also { on = it.key }.value
                Wanted.TOTAL -> found.values.sum()
                else -> found.values.average()
            }
        }
        if (wanted == Wanted.COMPARE) {
            val length = question.to.toEpochDay() - question.from.toEpochDay() + 1
            val earlier = within(question.from.minusDays(length), question.from.minusDays(1))
            before = if (earlier.isEmpty()) null else earlier.values.average()
        }
        return AskAnswer(question, wanted, value, on, found.size, before)
    }
}
