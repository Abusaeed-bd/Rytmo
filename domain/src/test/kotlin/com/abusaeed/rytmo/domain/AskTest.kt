package com.abusaeed.rytmo.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AskTest {
    private val today = LocalDate.of(2026, 3, 20)

    private fun read(text: String) = Ask.parse(text, today)

    private fun day(back: Long) = today.minusDays(back)

    private fun question(topic: Topic, wanted: Wanted, back: Long, until: Long = 0) =
        AskQuery(topic, wanted, day(back), day(until))

    @Test
    fun banglaQuestions() {
        assertEquals(question(Topic.SLEEP, Wanted.VALUE, 0), read("আজ কতক্ষণ ঘুমিয়েছি? ঘুম কত?"))
        assertEquals(question(Topic.SLEEP, Wanted.VALUE, 0), read("গতকাল রাতে ঘুম কেমন হয়েছে"))
        assertEquals(question(Topic.STEPS, Wanted.VALUE, 1, 1), read("গতকাল কত পদক্ষেপ হেঁটেছি"))
        assertEquals(question(Topic.HRV, Wanted.AVERAGE, 6), read("এই সপ্তাহে আমার HRV গড় কত"))
        assertEquals(question(Topic.DEEP, Wanted.VALUE, 13, 7), read("গত সপ্তাহে গভীর ঘুম কত ছিল"))
        assertEquals(question(Topic.SLEEP, Wanted.BEST, 29), read("সবচেয়ে ভালো ঘুম কবে হয়েছে?"))
        assertEquals(question(Topic.STEPS, Wanted.HIGHEST, 29), read("এই মাসে সবচেয়ে বেশি হেঁটেছি কবে"))
        assertEquals(question(Topic.STRESS, Wanted.LOWEST, 6), read("এই সপ্তাহে সবচেয়ে কম স্ট্রেস কবে"))
        assertEquals(question(Topic.HEART, Wanted.COMPARE, 6), read("হার্ট রেট কি গত সপ্তাহের চেয়ে বেড়েছে?"))
        assertEquals(question(Topic.WATER, Wanted.TOTAL, 9), read("গত ১০ দিনে মোট পানি কত"))
        assertEquals(question(Topic.RECOVERY, Wanted.VALUE, 3, 3), read("৩ দিন আগে রিকভারি কত ছিল"))
    }

    @Test
    fun banglishAndEnglish() {
        assertEquals(question(Topic.SLEEP, Wanted.VALUE, 1, 1), read("gotokal ghum koto"))
        assertEquals(question(Topic.SPO2, Wanted.AVERAGE, 6), read("average oxygen"))
        assertEquals(question(Topic.SLEEP, Wanted.VALUE, 0), read("How did I sleep last night?"))
        assertEquals(question(Topic.CALORIES, Wanted.TOTAL, 6), read("total calories this week"))
    }

    @Test
    fun morningIsNotYesterdayAndUnknownWordsGetNoAnswer() {
        assertEquals(question(Topic.STEPS, Wanted.VALUE, 0), read("সকালে কত স্টেপ হলো"))
        assertNull(read("আজ আবহাওয়া কেমন"))
        assertNull(read("remember this"))
    }

    @Test
    fun missingDaysAreNotZero() {
        val series = mapOf(day(0) to 400.0, day(2) to 500.0)
        val average = Ask.answer(question(Topic.SLEEP, Wanted.AVERAGE, 6), series)
        assertEquals(450.0, average.value!!, 0.01)
        assertEquals(2, average.days)
        assertNull(Ask.answer(question(Topic.SLEEP, Wanted.VALUE, 1, 1), series).value)
    }

    @Test
    fun aLowHeartRateIsTheBestOne() {
        val series = mapOf(day(0) to 60.0, day(1) to 55.0)
        val best = Ask.answer(question(Topic.HEART, Wanted.BEST, 6), series)
        assertEquals(Wanted.LOWEST, best.wanted)
        assertEquals(day(1), best.on)
    }

    @Test
    fun comparingLooksAtTheStretchBefore() {
        val series = mapOf(day(0) to 10.0, day(7) to 4.0, day(8) to 6.0)
        val answer = Ask.answer(question(Topic.HRV, Wanted.COMPARE, 6), series)
        assertEquals(10.0, answer.value!!, 0.01)
        assertEquals(5.0, answer.before!!, 0.01)
    }
}
