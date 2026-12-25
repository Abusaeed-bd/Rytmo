package com.abusaeed.rytmo.domain

import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate

/** What the band measured in one minute. Anything it did not measure stays null. */
data class BandMinute(val time: Instant, val heartRate: Int?, val hrv: Int?, val spo2: Int?)

/** One whole answer from the band. */
sealed interface BandReply {
    data class Battery(val percent: Int) : BandReply
    data class Live(val time: Instant, val heartRate: Int) : BandReply
    data class Sleep(val sessions: List<SleepSession>) : BandReply

    /**
     * [complete] is false if part of the answer could not be read; [stopped] then says why, with field
     * numbers and positions only, never a measured value.
     */
    data class Minutes(val minutes: List<BandMinute>, val complete: Boolean, val stopped: String? = null) : BandReply
    data class Stress(val samples: List<Sample>) : BandReply
}

/**
 * The part of the Kieslect BioKoop's Bluetooth language that has been matched against what Kstyle OS
 * showed for the same moments.
 *
 * Every packet starts 01, group, kind, command. Only the four requests in [Query] are ever sent, the
 * same ones Kstyle sends when it syncs: each asks to be told something and none changes the band.
 */
object Biokoop {
    const val SERVICE = "000056ff-0000-1000-8000-00805f9b34fb"
    const val WRITE = "000034f1-0000-1000-8000-00805f9b34fb"
    const val NOTIFY = "000034f2-0000-1000-8000-00805f9b34fb"
    const val SOURCE = "band"

    enum class Query(val group: Int, val kind: Int, val command: Int) {
        BATTERY(0xa4, 0xaa, 0x16),
        SLEEP(0xc6, 0xaa, 0x04),
        MINUTES(0xc6, 0xaa, 0x01),
        STRESS(0xe1, 0xaa, 0x02),
    }

    fun request(query: Query, from: Instant, to: Instant): ByteArray {
        val out = ByteArrayOutputStream()
        listOf(1, query.group, query.kind, query.command).forEach(out::write)
        fun time(instant: Instant) {
            val seconds = instant.epochSecond
            for (shift in 24 downTo 0 step 8) out.write((seconds shr shift).toInt() and 0xff)
        }
        if (query != Query.BATTERY) {
            out.write(if (query == Query.MINUTES) 10 else 8)
            time(from)
            time(to)
            if (query == Query.MINUTES) repeat(2) { out.write(0) }
        }
        return out.toByteArray()
    }

    /** Which request a packet answers, or null. */
    fun answers(packet: ByteArray): Query? =
        if (packet.size < 5 || packet[0].toInt() != 1) null
        else Query.entries.firstOrNull { packet.u8(1) == it.group && packet.u8(2) == it.kind && packet.u8(3) == it.command }

    /** What a reply adds to the saved readings. */
    fun readings(reply: BandReply): DayRaw = when (reply) {
        is BandReply.Minutes -> {
            fun samples(value: (BandMinute) -> Int?) =
                reply.minutes.mapNotNull { minute -> value(minute)?.let { Sample(minute.time, it.toDouble(), SOURCE) } }
            DayRaw(samples { it.heartRate }, samples { it.hrv }, samples { it.spo2 })
        }
        is BandReply.Sleep -> DayRaw(sleep = reply.sessions)
        is BandReply.Stress -> DayRaw(stress = reply.samples)
        else -> DayRaw()
    }

    /**
     * The days whose minutes should be asked for: everything since the last whole read, so that time
     * the app was closed is filled in. Yesterday and today are always asked for, and never more than
     * [MAX_DAYS] days. Oldest first.
     */
    fun daysToRead(today: LocalDate, lastRead: LocalDate?): List<LocalDate> {
        val earliest = today.minusDays(MAX_DAYS - 1L)
        val from = minOf(lastRead ?: earliest, today.minusDays(1))
        return generateSequence(maxOf(from, earliest)) { it.plusDays(1) }.takeWhile { !it.isAfter(today) }.toList()
    }

    const val MAX_DAYS = 6

    /** Packets about pairing or about which device this is. They are never kept or shown. */
    fun isPrivate(packet: ByteArray): Boolean =
        packet.size < 4 || packet.u8(1) == 0xe7 || (packet.u8(1) == 0xa4 && packet.u8(3) == 0xaa)

    /** Puts the pieces of long answers together. Not thread safe. */
    class Collector {
        private class Open(val data: ByteArrayOutputStream, var next: Int, val length: Int)

        private val open = HashMap<Query, Open>()

        /** A reply, once the last piece of it has arrived. */
        fun add(packet: ByteArray): BandReply? {
            if (packet.size < 5 || packet.u8(0) != 1) return null
            val group = packet.u8(1)
            val kind = packet.u8(2)
            val command = packet.u8(3)
            // The battery and the live heart rate fit in one packet, and the band also sends them unasked.
            if (group == 0xa4 && ((kind == 0xaa && command == 0x16) || (kind == 0xac && command == 0x01))) return battery(packet)
            if (group == 0xc6 && kind == 0xac && command == 0x01) return live(packet)

            val query = answers(packet) ?: return null
            // Sleep has one more byte before the piece number than the others.
            val at = if (query == Query.SLEEP) 5 else 4
            if (packet.u8(4) == 0xfd) {
                val whole = open.remove(query) ?: return null
                return decode(query, whole.data.toByteArray(), whole.length)
            }
            if (packet.size <= at) return null
            val number = packet.u8(at)
            if (number == 0) {
                val start = when (query) {
                    Query.SLEEP -> 8
                    Query.STRESS -> 7
                    else -> 6
                }
                if (packet.size < start) return null
                val length = if (query == Query.STRESS) (packet.u8(5) shl 8) or packet.u8(6) else 0
                val data = ByteArrayOutputStream()
                data.write(packet, start, packet.size - start)
                open[query] = Open(data, 1, length)
                return null
            }
            val current = open[query] ?: return null
            if (number != current.next) {
                // A piece is missing, so the rest cannot be trusted.
                open.remove(query)
                return null
            }
            current.next++
            current.data.write(packet, at + 1, packet.size - at - 1)
            return null
        }

        private fun decode(query: Query, data: ByteArray, length: Int): BandReply? = when (query) {
            Query.SLEEP -> BandReply.Sleep(sleep(data))
            Query.MINUTES -> minutes(data)
            Query.STRESS -> stress(data, length)
            Query.BATTERY -> null
        }
    }

    private fun battery(packet: ByteArray): BandReply? {
        // After the length: tag, length, value, repeated. Tag 1 is the charge.
        var at = 5
        while (at + 2 < packet.size) {
            val tag = packet.u8(at)
            val size = packet.u8(at + 1)
            if (tag == 1 && size == 1) return packet.u8(at + 2).takeIf { it <= 100 }?.let(BandReply::Battery)
            at += 2 + size
        }
        return null
    }

    private fun live(packet: ByteArray): BandReply? {
        if (packet.u8(4) != 0 || packet.size < 11) return null
        val time = Instant.ofEpochSecond(packet.u32(6))
        val values = values(packet, 10)?.first ?: return null
        val heartRate = values[HEART] ?: values[HEART_OTHER] ?: return null
        return heartRate.takeIf { it in 25..250 }?.let { BandReply.Live(time, it) }
    }

    /** Records of 7 bytes: start time, minutes, stage. */
    private fun sleep(data: ByteArray): List<SleepSession> {
        class Record(val start: Long, val minutes: Int, val stage: Int) {
            val end get() = start + minutes * 60L
        }
        val records = (0..data.size - 7 step 7)
            .map { Record(data.u32(it), data.u16(it + 4), data.u8(it + 6)) }
            .sortedBy { it.start }
        val nights = mutableListOf<MutableList<Record>>()
        records.forEach { record ->
            val night = nights.lastOrNull()
            if (night == null || record.start - night.maxOf { it.end } > 3600) nights.add(mutableListOf(record))
            else night.add(record)
        }
        return nights.mapNotNull { night ->
            val stages = mutableListOf<StageSpan>()
            var reached = night.first().start
            fun awakeUntil(time: Long) {
                if (time > reached) stages += StageSpan(Instant.ofEpochSecond(reached), Instant.ofEpochSecond(time), StageType.AWAKE)
            }
            night.forEach { record ->
                // Time the band gave no stage to is time awake.
                awakeUntil(record.start)
                if (record.minutes > 0) {
                    val type = when (record.stage) {
                        1 -> StageType.DEEP
                        2 -> StageType.LIGHT
                        4 -> StageType.REM
                        else -> StageType.UNKNOWN
                    }
                    stages += StageSpan(Instant.ofEpochSecond(record.start), Instant.ofEpochSecond(record.end), type)
                }
                reached = maxOf(reached, record.end)
            }
            if (stages.none { it.type == StageType.DEEP || it.type == StageType.LIGHT || it.type == StageType.REM }) null
            else SleepSession(Instant.ofEpochSecond(night.first().start), Instant.ofEpochSecond(reached), stages, SOURCE)
        }
    }

    private const val HEART_OTHER = 4
    private const val SPO2 = 9
    private const val HEART = 12
    private const val HRV = 26

    /** How many bytes each numbered value takes. A number not listed cannot be skipped over. */
    private val WIDTHS = mapOf(
        1 to 1, 2 to 1, 3 to 2, 4 to 1, 5 to 1, 6 to 1, 7 to 1, 9 to 1, 10 to 1,
        11 to 2, 12 to 1, 13 to 1, 17 to 2, 18 to 2, 26 to 2, 27 to 2,
    )

    /** The numbers of the values that follow (up to 4 bytes, the top bit saying another comes). */
    private fun fields(data: ByteArray, from: Int): Pair<List<Int>, Int> {
        var at = from
        var mask = 0L
        var bytes = 0
        while (at < data.size) {
            val byte = data.u8(at++)
            mask = mask or (byte.toLong() shl (8 * bytes))
            bytes++
            if (byte < 128 || bytes == 4) break
        }
        return (1..32).filter { it % 8 != 0 && mask shr (it - 1) and 1L == 1L } to at
    }

    /** Which values follow, then the values. Returns them and where the next thing starts. */
    private fun values(data: ByteArray, from: Int): Pair<Map<Int, Int>, Int>? {
        val (present, start) = fields(data, from)
        var at = start
        if (present.isEmpty()) return null
        val result = HashMap<Int, Int>()
        present.forEach { number ->
            val width = WIDTHS[number] ?: return null
            if (at + width > data.size) return null
            var value = 0
            repeat(width) { value = (value shl 8) or data.u8(at++) }
            result[number] = value
        }
        return result to at
    }

    /** One byte, the time the minutes are counted from, then for each minute: its number and values. */
    private fun minutes(data: ByteArray): BandReply? {
        if (data.size < 5) return null
        val base = data.u32(1)
        val result = mutableListOf<BandMinute>()
        var at = 5
        var stopped: String? = null
        while (at + 3 <= data.size) {
            val minute = data.u16(at)
            if (minute > 1439) {
                stopped = "not a minute, at byte $at of ${data.size}"
                break
            }
            val read = values(data, at + 2)
            if (read == null) {
                stopped = "fields ${fields(data, at + 2).first} at minute $minute, byte $at of ${data.size}"
                break
            }
            val (values, next) = read
            at = next
            result += BandMinute(
                Instant.ofEpochSecond(base + minute * 60L),
                values[HEART]?.takeIf { it in 25..250 },
                values[HRV]?.takeIf { it in 1..300 },
                values[SPO2]?.takeIf { it in 50..100 },
            )
        }
        val complete = at == data.size
        if (!complete && stopped == null) stopped = "${data.size - at} bytes left over"
        return BandReply.Minutes(result, complete, stopped)
    }

    /** A start time, then one byte for every minute. 0 and 1 are not readings. */
    private fun stress(data: ByteArray, length: Int): BandReply? {
        if (data.size < 4) return null
        val start = data.u32(0)
        val count = minOf(length, data.size - 4)
        return BandReply.Stress(
            (0 until count).mapNotNull { minute ->
                data.u8(4 + minute).takeIf { it in 2..100 }
                    ?.let { Sample(Instant.ofEpochSecond(start + minute * 60L), it.toDouble(), SOURCE) }
            },
        )
    }

    private fun ByteArray.u8(at: Int) = this[at].toInt() and 0xff
    private fun ByteArray.u16(at: Int) = (u8(at) shl 8) or u8(at + 1)
    private fun ByteArray.u32(at: Int) = (u16(at).toLong() shl 16) or u16(at + 2).toLong()
}
