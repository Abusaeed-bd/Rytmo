package com.abusaeed.rytmo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abusaeed.rytmo.domain.DataType
import com.abusaeed.rytmo.domain.DayDetail
import com.abusaeed.rytmo.domain.DaySummary
import com.abusaeed.rytmo.domain.HealthMonitor
import com.abusaeed.rytmo.domain.Sources
import com.abusaeed.rytmo.domain.VitalStatus
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

private class Row3(val name: String, val glyph: String, val color: Color, val unit: String, val minSpread: Double, val pick: (DaySummary) -> Double?)

@Composable
fun BodyScreen(state: HomeState, profile: Profile) {
    val date = LocalDate.now()
    val zone = ZoneId.systemDefault()
    val start = date.atStartOfDay(zone).toInstant()
    val end = date.plusDays(1).atStartOfDay(zone).toInstant()
    fun readings(type: DataType) = Sources.preferred(state.today?.readings?.get(type).orEmpty()).sortedBy { it.time }

    val vitals = listOf(
        Row3("HRV", Glyph.PULSE, Palette.Hrv, "ms", 3.0) { it.hrvMs },
        Row3(tr("Sleeping heart rate", "ঘুমের হার্ট রেট"), Glyph.HEART, Palette.Heart, "bpm", 2.0) { it.sleepHr },
        Row3("SpO₂", Glyph.DROP, Palette.Oxygen, "%", 0.7) { it.spo2 },
    ).map { it to HealthMonitor.check(date, state.days, it.minSpread, it.pick) }
    val judged = vitals.filter { it.second.value != null && it.second.range != null }
    val inRange = judged.count { it.second.status == VitalStatus.IN_RANGE }

    Rise(0) {
        TintCard(Palette.Heart) {
            CardHead(tr("Health monitor", "হেলথ মনিটর"), Glyph.HEART, Palette.Heart, Motion.BEAT, period = 1200) {
                if (judged.isNotEmpty()) {
                    Pill(
                        tr("$inRange of ${judged.size} in range", "${judged.size}টার মধ্যে $inRange টা ঠিক"),
                        if (inRange == judged.size) Palette.Good else Palette.Warn,
                    )
                }
            }
            vitals.forEach { (row, vital) ->
                val (status, statusColor) = vitalWord(vital)
                Column(Modifier.padding(top = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        IconChip(row.glyph, row.color, filled = row.glyph != Glyph.PULSE)
                        Column(Modifier.weight(1f)) {
                            Text(row.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(status, color = statusColor, fontSize = 12.sp)
                        }
                        BigValue(vital.value?.let { "${it.roundToInt()}" } ?: "—", if (vital.value == null) "" else row.unit, size = 24)
                    }
                    val value = vital.value
                    val range = vital.range
                    if (value != null && range != null) {
                        RangeBar(value, range.low, range.high, statusColor, status)
                        Muted(tr("usual ${range.low.roundToInt()} – ${range.high.roundToInt()} ${row.unit}", "সাধারণত ${range.low.roundToInt()} – ${range.high.roundToInt()} ${row.unit}"))
                    }
                }
            }
            Muted(
                tr(
                    "Compares last night with your own last 28 days. It does not detect illness.",
                    "গত রাতকে আপনার নিজের গত ২৮ দিনের সাথে মেলায়। এটা রোগ ধরতে পারে না।",
                ),
            )
        }
    }

    val heart = readings(DataType.HEART_RATE)
    Rise(1) {
        TintCard {
            CardHead(tr("Heart rate today", "আজকের হার্ট রেট"), Glyph.HEART, Palette.Heart, Motion.BEAT, period = 1000) {
                heart.lastOrNull()?.let { BigValue("${it.value.roundToInt()}", "bpm", Palette.Heart, 26) }
            }
            if (heart.isEmpty()) {
                Muted(tr("No readings", "রিডিং নেই"))
            } else {
                heart.lastOrNull()?.let { Muted(tr("latest, at ${clock(it.time)}", "সর্বশেষ, ${clock(it.time)}-এ")) }
                HourlyRange(DayDetail.hourly(heart, zone), tr("Heart rate by hour", "ঘণ্টাভিত্তিক হার্ট রেট"))
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill(tr("Lowest ${heart.minOf { it.value }.roundToInt()}", "সর্বনিম্ন ${heart.minOf { it.value }.roundToInt()}"), Palette.Brand)
                    Pill(tr("Highest ${heart.maxOf { it.value }.roundToInt()}", "সর্বোচ্চ ${heart.maxOf { it.value }.roundToInt()}"), Palette.Heart)
                    Pill(tr("${heart.size} readings", "${heart.size}টা রিডিং"), Palette.Muted)
                }
            }
        }
    }

    val hrv = readings(DataType.HRV)
    val usualHrv = state.days.filter { it.date.isBefore(date) && !it.date.isBefore(date.minusDays(28)) }
        .mapNotNull { it.hrvMs }.takeIf { it.size >= HealthMonitor.MIN_NIGHTS }?.average()
    Rise(2) {
        TintCard {
            CardHead(tr("HRV today", "আজকের HRV"), Glyph.PULSE, Palette.Hrv, Motion.BREATHE, filled = false) {
                hrv.lastOrNull()?.let { BigValue("${it.value.roundToInt()}", "ms", Palette.Hrv, 26) }
            }
            if (hrv.isEmpty()) {
                Muted(tr("No readings", "রিডিং নেই"))
            } else {
                TimeChart(hrv.map { it.time to it.value }, start, end, listOf(20, 60, 100), Palette.Hrv, "HRV", usualHrv)
                if (usualHrv != null) Muted(tr("Dashed line: your usual night, ${usualHrv.roundToInt()} ms", "কাটা দাগ: আপনার রাতের স্বাভাবিক, ${usualHrv.roundToInt()} ms"))
            }
        }
    }

    val spo2 = readings(DataType.SPO2)
    Rise(3) {
        TintCard {
            CardHead(tr("Blood oxygen today", "আজকের অক্সিজেন"), Glyph.DROP, Palette.Oxygen, Motion.BOB) {
                if (spo2.isNotEmpty()) {
                    BigValue("${spo2.minOf { it.value }.roundToInt()}–${spo2.maxOf { it.value }.roundToInt()}", "%", Palette.Oxygen, 24)
                }
            }
            if (spo2.isEmpty()) Muted(tr("No readings", "রিডিং নেই"))
            else TimeChart(spo2.map { it.time to it.value }, start, end, listOf(94, 97, 100), Palette.Oxygen, "SpO2", peaks = 0)
        }
    }

    val stress = state.today?.stress.orEmpty().sortedBy { it.time }
    Rise(4) {
        TintCard {
            CardHead(tr("Stress today", "আজকের stress"), Glyph.PULSE, Palette.Energy, Motion.BREATHE) {
                stress.lastOrNull()?.let { BigValue("${it.value.roundToInt()}", "", Palette.Energy, 26) }
            }
            if (stress.isEmpty()) {
                Muted(
                    tr(
                        "No readings. Read the band in Settings, under BioKoop band.",
                        "রিডিং নেই। Settings-এর BioKoop ব্যান্ড থেকে পড়ুন।",
                    ),
                )
            } else {
                Muted(tr("latest, at ${clock(stress.last().time)}", "সর্বশেষ, ${clock(stress.last().time)}-এ"))
                if (stress.size > 1) TimeChart(stress.map { it.time to it.value }, start, end, listOf(30, 60, 80), Palette.Energy, "Stress")
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill(tr("Average ${stress.map { it.value }.average().roundToInt()}", "গড় ${stress.map { it.value }.average().roundToInt()}"), Palette.Energy)
                    Pill(tr("Highest ${stress.maxOf { it.value }.roundToInt()}", "সর্বোচ্চ ${stress.maxOf { it.value }.roundToInt()}"), Palette.Warn)
                }
                Muted(tr("The band's own number, not a medical measure.", "ব্যান্ডের নিজস্ব সংখ্যা, চিকিৎসার মাপ নয়।"))
            }
        }
    }

    Rise(5) { ResilienceCard(state, profile) }
}
