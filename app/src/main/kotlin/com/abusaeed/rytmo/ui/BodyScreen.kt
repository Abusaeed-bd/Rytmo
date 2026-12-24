package com.abusaeed.rytmo.ui

import androidx.compose.runtime.Composable
import com.abusaeed.rytmo.domain.DataType
import com.abusaeed.rytmo.domain.DayDetail
import com.abusaeed.rytmo.domain.DaySummary
import com.abusaeed.rytmo.domain.HealthMonitor
import com.abusaeed.rytmo.domain.Sources
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
fun BodyScreen(state: HomeState) {
    val date = LocalDate.now()
    val zone = ZoneId.systemDefault()
    val start = date.atStartOfDay(zone).toInstant()
    val end = date.plusDays(1).atStartOfDay(zone).toInstant()
    fun readings(type: DataType) = Sources.preferred(state.today?.readings?.get(type).orEmpty())

    Title(tr("Body", "শরীর"))

    Panel {
        Heading(tr("Health monitor", "হেলথ মনিটর"))
        Monitor(state, date, "HRV", "ms", 3.0) { it.hrvMs }
        Monitor(state, date, tr("Sleeping heart rate", "ঘুমের হার্ট রেট"), "bpm", 2.0) { it.sleepHr }
        Monitor(state, date, "SpO₂", "%", 0.7) { it.spo2 }
        Muted(
            tr(
                "Compares last night with your own last 28 days. It does not detect illness.",
                "গত রাতকে আপনার নিজের গত ২৮ দিনের সাথে মেলায়। এটা রোগ ধরতে পারে না।",
            ),
        )
    }

    val hrv = readings(DataType.HRV)
    val usualHrv = state.days.filter { it.date.isBefore(date) && !it.date.isBefore(date.minusDays(28)) }
        .mapNotNull { it.hrvMs }.takeIf { it.size >= HealthMonitor.MIN_NIGHTS }?.average()
    Panel {
        Heading(tr("HRV today (ms)", "আজকের HRV (ms)"), "${hrv.size}")
        if (hrv.isEmpty()) Muted(tr("No readings", "রিডিং নেই"))
        else TimeChart(hrv.map { it.time to it.value }, start, end, listOf(20, 60, 100), Palette.Mint, "HRV", usualHrv)
    }

    val heart = readings(DataType.HEART_RATE)
    Panel {
        Heading(tr("Heart rate today", "আজকের হার্ট রেট"), "${heart.size}")
        if (heart.isEmpty()) {
            Muted(tr("No readings", "রিডিং নেই"))
        } else {
            HourlyRange(DayDetail.hourly(heart, zone), tr("Heart rate by hour", "ঘণ্টাভিত্তিক হার্ট রেট"))
            Muted(
                tr(
                    "Lowest ${heart.minOf { it.value }.roundToInt()}, highest ${heart.maxOf { it.value }.roundToInt()} bpm",
                    "সর্বনিম্ন ${heart.minOf { it.value }.roundToInt()}, সর্বোচ্চ ${heart.maxOf { it.value }.roundToInt()} bpm",
                ),
            )
        }
    }

    val spo2 = readings(DataType.SPO2)
    Panel {
        Heading("SpO₂ (%)", "${spo2.size}")
        if (spo2.isEmpty()) Muted(tr("No readings", "রিডিং নেই"))
        else TimeChart(spo2.map { it.time to it.value }, start, end, listOf(94, 97, 100), Palette.Indigo, "SpO2")
    }

    Panel {
        Heading("Stress", tr("Later", "পরে"), Palette.Amber)
        Muted(tr("Needs a direct link to the band, which is not built yet.", "ব্যান্ডের সাথে সরাসরি সংযোগ লাগবে, যা এখনো বানানো হয়নি।"))
    }
}

@Composable
private fun Monitor(
    state: HomeState,
    date: LocalDate,
    name: String,
    unit: String,
    minSpread: Double,
    pick: (DaySummary) -> Double?,
) {
    val vital = HealthMonitor.check(date, state.days, minSpread, pick)
    val (status, color) = vitalWord(vital)
    Line(name, vital.value?.let { "${it.roundToInt()} $unit" } ?: "—", status, color)
    val value = vital.value
    val range = vital.range
    if (value != null && range != null) {
        RangeBar(value, range.low, range.high, color, status)
        Muted(tr("Usual ${range.low.roundToInt()} to ${range.high.roundToInt()} $unit", "স্বাভাবিক ${range.low.roundToInt()} থেকে ${range.high.roundToInt()} $unit"))
    }
}
