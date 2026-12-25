package com.abusaeed.rytmo.domain

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every packet here is made up. No real readings are kept in the repository. */
class BiokoopTest {
    private val start = 1_000_000_000L
    private val time = "3b9aca00"

    private fun bytes(hex: String): ByteArray {
        val clean = hex.replace(" ", "")
        return ByteArray(clean.length / 2) { clean.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    }

    private fun at(minutes: Int) = Instant.ofEpochSecond(start + minutes * 60L)

    @Test
    fun requestsOnlyAskForData() {
        val from = at(0)
        assertArrayEquals(bytes("01a4aa16"), Biokoop.request(Biokoop.Query.BATTERY, from, from))
        assertArrayEquals(bytes("01c6aa04 08 $time $time"), Biokoop.request(Biokoop.Query.SLEEP, from, from))
        assertArrayEquals(bytes("01c6aa01 0a $time $time 0000"), Biokoop.request(Biokoop.Query.MINUTES, from, from))
        assertArrayEquals(bytes("01e1aa02 08 $time $time"), Biokoop.request(Biokoop.Query.STRESS, from, from))
        Biokoop.Query.entries.forEach { assertEquals(0xaa, it.kind) }
    }

    @Test
    fun batteryAndLiveHeartRate() {
        val collector = Biokoop.Collector()
        assertEquals(BandReply.Battery(70), collector.add(bytes("01a4aa16 06 010146 020100")))
        assertEquals(BandReply.Live(at(0), 72), collector.add(bytes("01c6ac01 00 06 $time 08 48")))
        assertEquals(BandReply.Live(at(0), 72), collector.add(bytes("01c6ac01 00 0a $time b808 47 47 47 48")))
        assertNull(collector.add(bytes("01c6ac01 fd 00")))
    }

    @Test
    fun sleepInTwoPiecesWithATimeAwake() {
        val collector = Biokoop.Collector()
        // Light for 30 minutes, 10 minutes with no stage, deep for 20, then the end of the night.
        val later = (start + 40 * 60).toString(16)
        val end = (start + 60 * 60).toString(16)
        assertNull(collector.add(bytes("01c6aa04 00 00 0015 $time 001e 02")))
        assertNull(collector.add(bytes("01c6aa04 00 01 $later 0014 01 $end 0000 07")))
        val reply = collector.add(bytes("01c6aa04 fd 00")) as BandReply.Sleep
        val night = reply.sessions.single()
        assertEquals(at(0), night.start)
        assertEquals(at(60), night.end)
        assertEquals(listOf(StageType.LIGHT, StageType.AWAKE, StageType.DEEP), night.stages.map { it.type })
        assertEquals(at(30), night.stages[1].start)
        assertEquals(at(40), night.stages[1].end)
    }

    @Test
    fun minuteValues() {
        val collector = Biokoop.Collector()
        // Minute 5 has HRV (number 26), minute 7 has blood oxygen (number 9).
        assertNull(collector.add(bytes("01c6aa01 00 00 00 $time 0005 80808002 0029")))
        assertNull(collector.add(bytes("01c6aa01 01 0007 8001 62")))
        val reply = collector.add(bytes("01c6aa01 fd 00")) as BandReply.Minutes
        assertTrue(reply.complete)
        assertEquals(listOf(BandMinute(at(5), null, 41, null), BandMinute(at(7), null, null, 98)), reply.minutes)
    }

    @Test
    fun anUnknownValueStopsReading() {
        val collector = Biokoop.Collector()
        // Number 14 has no known width.
        collector.add(bytes("01c6aa01 00 00 00 $time 0005 8001 62 0006 8020 0000"))
        val reply = collector.add(bytes("01c6aa01 fd 00")) as BandReply.Minutes
        assertEquals(false, reply.complete)
        assertEquals(1, reply.minutes.size)
    }

    @Test
    fun stressSkipsEmptyMinutes() {
        val collector = Biokoop.Collector()
        collector.add(bytes("01e1aa02 00 0004 $time 01 00"))
        collector.add(bytes("01e1aa02 01 28 00 0000"))
        val reply = collector.add(bytes("01e1aa02 fd 00")) as BandReply.Stress
        assertEquals(listOf(Sample(at(2), 40.0, Biokoop.SOURCE)), reply.samples)
    }

    @Test
    fun aMissingPieceDropsTheAnswer() {
        val collector = Biokoop.Collector()
        collector.add(bytes("01e1aa02 00 0004 $time 28"))
        collector.add(bytes("01e1aa02 02 28 28"))
        assertNull(collector.add(bytes("01e1aa02 fd 00")))
    }

    @Test
    fun pairingAndDevicePacketsArePrivate() {
        assertTrue(Biokoop.isPrivate(bytes("01e7ab010100")))
        assertTrue(Biokoop.isPrivate(bytes("01a4aaaa00")))
        assertEquals(false, Biokoop.isPrivate(bytes("01c6ac0100")))
    }

    @Test
    fun theBandFillsWhatKstyleHasNotWritten() {
        val kstyle = Sample(at(1), 40.0, Sources.KSTYLE)
        val same = Sample(at(1), 41.0, Biokoop.SOURCE)
        val newer = Sample(at(11), 50.0, Biokoop.SOURCE)
        val other = Sample(at(5), 90.0, "another.app")
        assertEquals(listOf(kstyle, newer), Sources.preferred(listOf(same, newer, other, kstyle)))
        assertEquals(listOf(same, newer), Sources.preferred(listOf(newer, other, same)))
    }

    @Test
    fun theLongerRecordOfASleepWins() {
        fun sleep(from: Int, to: Int, source: String) = SleepSession(at(from), at(to), emptyList(), source)
        val short = sleep(0, 100, Sources.KSTYLE)
        val long = sleep(0, 400, Biokoop.SOURCE)
        val nap = sleep(900, 930, Sources.KSTYLE)
        assertEquals(listOf(long, nap), Sources.preferredSleep(listOf(nap, short, long)))
    }

    @Test
    fun anUnknownValueStopsReadingAndSaysWhich() {
        val collector = Biokoop.Collector()
        // Minute 5 is known, minute 7 carries value number 14, whose width is not known.
        assertNull(collector.add(bytes("01c6aa01 00 00 00 $time 0005 80808002 0029")))
        assertNull(collector.add(bytes("01c6aa01 01 0007 8020 62")))
        val reply = collector.add(bytes("01c6aa01 fd 00")) as BandReply.Minutes
        assertEquals(false, reply.complete)
        assertEquals(1, reply.minutes.size)
        assertTrue(reply.stopped!!.startsWith("fields [14] at minute 7"))
    }

    @Test
    fun asksForEveryDaySinceTheLastRead() {
        val today = LocalDate.of(2026, 3, 10)
        // Never read: as far back as is asked for.
        assertEquals(6, Biokoop.daysToRead(today, null).size)
        // Read today or yesterday: yesterday and today.
        assertEquals(listOf(today.minusDays(1), today), Biokoop.daysToRead(today, today))
        assertEquals(listOf(today.minusDays(1), today), Biokoop.daysToRead(today, today.minusDays(1)))
        // Closed for three days: those days too, starting with the one last read.
        assertEquals(today.minusDays(3), Biokoop.daysToRead(today, today.minusDays(3)).first())
        // Closed for a month: capped.
        assertEquals(today.minusDays(5), Biokoop.daysToRead(today, today.minusDays(30)).first())
    }

    @Test
    fun stressIsKeptAndComesBack() {
        val at = Instant.ofEpochSecond(1_700_000_000)
        val day = DayRaw().plus(Biokoop.readings(BandReply.Stress(listOf(Sample(at, 40.0, Biokoop.SOURCE)))))
        assertEquals(day, RawCodec.decode(RawCodec.encode(day)))
        assertEquals(1, day.plus(day).stress.size)
    }
}
