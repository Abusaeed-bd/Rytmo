package com.abusaeed.rytmo.ui

import android.content.Context
import android.os.Build
import android.util.Log
import com.abusaeed.rytmo.data.BandLink
import com.abusaeed.rytmo.data.FoundDevice
import com.abusaeed.rytmo.data.LinkStep
import com.abusaeed.rytmo.data.Settings
import com.abusaeed.rytmo.domain.BandReply
import com.abusaeed.rytmo.domain.Biokoop
import com.abusaeed.rytmo.domain.DayRaw
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class BandPart { BATTERY, SLEEP, MINUTES, STRESS }

data class BandState(
    val allowed: Boolean = false,
    val bluetoothOn: Boolean = false,
    val devices: List<FoundDevice> = emptyList(),
    val address: String = "",
    val auto: Boolean = false,
    val step: LinkStep = LinkStep.NONE,
    val reading: Boolean = false,
    /** Which parts of the last read got an answer. */
    val answered: Map<BandPart, Boolean> = emptyMap(),
    val readAt: Instant? = null,
    val battery: Int? = null,
    val live: BandReply.Live? = null,
    val found: DayRaw = DayRaw(),
    /** True if part of a day's answer could not be understood. */
    val partial: Boolean = false,
    /** How the reading went, for the test report. No measured values. */
    val notes: List<String> = emptyList(),
)

/** Reading the band: connect, ask, save. */
class BandController(
    context: Context,
    private val scope: CoroutineScope,
    private val save: suspend (DayRaw) -> Unit,
) {
    private val settings = Settings(context)
    private val link = BandLink(context)
    private val mutable = MutableStateFlow(BandState(address = settings.bandAddress, auto = settings.bandAuto))
    val state = mutable.asStateFlow()
    private var job: Job? = null
    private var lastAutomatic = 0L

    init {
        link.onStep = { step -> mutable.update { it.copy(step = step) } }
        link.onReply = { reply ->
            when (reply) {
                is BandReply.Battery -> mutable.update { it.copy(battery = reply.percent) }
                is BandReply.Live -> mutable.update { it.copy(live = reply) }
                else -> {
                    if (reply is BandReply.Minutes) note(reply)
                    val readings = Biokoop.readings(reply)
                    mutable.update { it.copy(found = it.found.plus(readings)) }
                }
            }
        }
    }

    private fun note(reply: BandReply.Minutes) {
        val time = DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(ZoneId.systemDefault())
        val span = if (reply.minutes.isEmpty()) "none" else
            "${time.format(reply.minutes.first().time)}..${time.format(reply.minutes.last().time)}"
        val line = "minutes records=${reply.minutes.size} $span complete=${reply.complete}" +
            (reply.stopped?.let { " stopped: $it" } ?: "")
        mutable.update { it.copy(notes = it.notes + line, partial = it.partial || !reply.complete) }
    }

    /** Looks again at the permission, Bluetooth and the known devices. */
    fun look() {
        val devices = link.devices()
        mutable.update {
            it.copy(
                allowed = link.allowed(), bluetoothOn = link.bluetoothOn(), devices = devices,
                address = settings.bandAddress, auto = settings.bandAuto,
            )
        }
    }

    fun choose(address: String) {
        if (address != settings.bandAddress) settings.bandReadDay = null
        settings.bandAddress = address
        look()
        read(stay = true)
    }

    fun setAuto(on: Boolean) {
        settings.bandAuto = on
        look()
    }

    /** Called when the app comes to the front; at most once in ten minutes. */
    fun automatic() {
        if (!settings.bandAuto || settings.bandAddress.isEmpty() || !link.bluetoothOn()) return
        val now = System.currentTimeMillis()
        if (now - lastAutomatic < 10 * 60_000) return
        lastAutomatic = now
        read(stay = false)
    }

    /** With [stay] the line is kept open afterwards, so live readings keep arriving. */
    fun read(stay: Boolean) {
        val address = settings.bandAddress
        if (address.isEmpty() || job?.isActive == true || !link.bluetoothOn()) return
        job = scope.launch {
            mutable.update { it.copy(reading = true, answered = emptyMap(), found = DayRaw(), partial = false, notes = emptyList()) }
            try {
                if (link.step != LinkStep.READY && !link.connect(address)) return@launch
                val wholeDay = ask()
                // The oldest night asked for may be cut off at its start, so it is not saved.
                val zone = ZoneId.systemDefault()
                val oldest = LocalDate.now(zone).minusDays(NIGHTS)
                val found = mutable.value.found.let { all ->
                    all.copy(sleep = all.sleep.filter { it.end.atZone(zone).toLocalDate().isAfter(oldest) })
                }
                if (!found.isEmpty) save(found)
                // Only a read with no gap in it moves the mark forward, so a broken one is asked again.
                if (wholeDay != null) settings.bandReadDay = wholeDay
                mutable.update { it.copy(readAt = Instant.now()) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Rytmo", "Band read failed: ${e.javaClass.simpleName}")
            } finally {
                mutable.update { it.copy(reading = false) }
                if (!stay) link.close()
            }
        }
    }

    /** Asks for everything. Returns today if the minutes of every day asked for were answered. */
    private suspend fun ask(): LocalDate? {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        fun start(date: LocalDate) = date.atStartOfDay(zone).toInstant()
        fun end(date: LocalDate) = start(date.plusDays(1)).minusSeconds(1)

        suspend fun part(part: BandPart, query: Biokoop.Query, from: LocalDate, to: LocalDate): Boolean {
            val got = link.read(query, start(from), end(to)) != null
            mutable.update { it.copy(answered = it.answered + (part to (got || it.answered[part] == true))) }
            return got
        }
        part(BandPart.BATTERY, Biokoop.Query.BATTERY, today, today)
        part(BandPart.SLEEP, Biokoop.Query.SLEEP, today.minusDays(NIGHTS), today)
        // One day at a time, as Kstyle asks for them.
        val days = Biokoop.daysToRead(today, settings.bandReadDay)
        var all = true
        for (day in days) {
            val got = part(BandPart.MINUTES, Biokoop.Query.MINUTES, day, day)
            mutable.update { it.copy(notes = it.notes + "asked minutes of $day answered=$got") }
            if (!got) all = false
        }
        for (day in days) part(BandPart.STRESS, Biokoop.Query.STRESS, day, day)
        return today.takeIf { all }
    }

    private companion object {
        const val NIGHTS = 5L
    }

    fun close() {
        job?.cancel()
        link.close()
    }

    /** What happened, with counts and times only: no readings, no address and no pairing code. */
    fun report(): String {
        val s = mutable.value
        return buildString {
            appendLine("Abeat Insight band test")
            appendLine("Android ${Build.VERSION.RELEASE} (${Build.MANUFACTURER} ${Build.MODEL})")
            appendLine("allowed=${s.allowed} bluetooth=${s.bluetoothOn} devices=${s.devices.size} connected=${s.devices.count { it.connected }}")
            appendLine("step=${s.step} status=${link.status} mtu=${link.mtu}")
            appendLine("answered=" + BandPart.entries.joinToString { "$it:${s.answered[it]}" })
            appendLine("sleep=${s.found.sleep.size} hr=${s.found.heartRate.size} hrv=${s.found.hrv.size} spo2=${s.found.spo2.size} stress=${s.found.stress.size} live=${s.live != null}")
            appendLine("packets=" + link.received.entries.joinToString { "${it.key}x${it.value}" })
            s.notes.forEach(::appendLine)
        }
    }
}
