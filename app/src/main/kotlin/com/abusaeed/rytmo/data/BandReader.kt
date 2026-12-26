package com.abusaeed.rytmo.data

import android.content.Context
import com.abusaeed.rytmo.domain.BandReply
import com.abusaeed.rytmo.domain.Biokoop
import com.abusaeed.rytmo.domain.DayRaw
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

enum class BandPart { BATTERY, SLEEP, MINUTES, STRESS }

/** What is asked of the band, the same whether the app is open or not. */
object BandReader {
    /** Only one read of the band at a time, whoever starts it. */
    val busy = Mutex()

    private const val NIGHTS = 5L

    /** Before this hour the band may still hold late minutes of the day before. */
    private const val LATE_HOUR = 4

    private const val MINUTE_ROUNDS = 12
    private const val CLOSE_ENOUGH = 5L

    suspend fun ask(link: BandLink, answered: (BandPart, LocalDate, Boolean) -> Unit) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        fun start(date: LocalDate) = date.atStartOfDay(zone).toInstant()
        fun end(date: LocalDate) = start(date.plusDays(1)).minusSeconds(1)

        suspend fun part(part: BandPart, query: Biokoop.Query, from: LocalDate, to: LocalDate) {
            answered(part, to, link.read(query, start(from), end(to)) != null)
        }
        part(BandPart.BATTERY, Biokoop.Query.BATTERY, today, today)
        part(BandPart.SLEEP, Biokoop.Query.SLEEP, today.minusDays(NIGHTS), today)
        // One day at a time, as Kstyle asks for them. The band only hands out a recent stretch of
        // minutes, so reading often is what builds up the day.
        if (LocalTime.now(zone).hour < LATE_HOUR) {
            part(BandPart.MINUTES, Biokoop.Query.MINUTES, today.minusDays(1), today.minusDays(1))
        }
        newerMinutes(link, today, start(today), end(today), answered)
        part(BandPart.STRESS, Biokoop.Query.STRESS, today.minusDays(1), today.minusDays(1))
        part(BandPart.STRESS, Biokoop.Query.STRESS, today, today)
    }

    /**
     * One answer holds only so many minutes, and they are not always the latest ones. While it ends
     * well before now, the same request is made again from where it ended. It stops as soon as the
     * band has nothing later to give.
     */
    private suspend fun newerMinutes(
        link: BandLink,
        today: LocalDate,
        from: Instant,
        to: Instant,
        answered: (BandPart, LocalDate, Boolean) -> Unit,
    ) {
        var after = from
        for (round in 1..MINUTE_ROUNDS) {
            val reply = link.read(Biokoop.Query.MINUTES, after, to) as? BandReply.Minutes
            if (round == 1) answered(BandPart.MINUTES, today, reply != null)
            val last = reply?.minutes?.maxOfOrNull { it.time } ?: return
            if (last < after || Duration.between(last, Instant.now()).toMinutes() < CLOSE_ENOUGH) return
            after = last.plusSeconds(60)
        }
    }

    /** The oldest night asked for may be cut off at its start, so it is not kept. */
    fun trim(found: DayRaw): DayRaw {
        val zone = ZoneId.systemDefault()
        val oldest = LocalDate.now(zone).minusDays(NIGHTS)
        return found.copy(sleep = found.sleep.filter { it.end.atZone(zone).toLocalDate().isAfter(oldest) })
    }

    /** A read with no screen: connect, ask, save, disconnect. False if the band was not reached. */
    suspend fun readAndSave(context: Context): Boolean = withContext(Dispatchers.Main) {
        val settings = Settings(context)
        val link = BandLink(context)
        val address = settings.bandAddress
        if (address.isEmpty() || !link.bluetoothOn() || !busy.tryLock()) return@withContext false
        var found = DayRaw()
        link.onReply = { found = found.plus(Biokoop.readings(it)) }
        try {
            if (!link.connect(address)) return@withContext false
            ask(link) { _, _, _ -> }
            val kept = trim(found)
            if (!kept.isEmpty) {
                val dao = RytmoDatabase.get(context).days()
                Repository(HealthSource(context), dao, settings).saveBand(kept)
            }
            true
        } finally {
            link.close()
            busy.unlock()
        }
    }
}
