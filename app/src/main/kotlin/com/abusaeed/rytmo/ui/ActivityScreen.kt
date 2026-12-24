package com.abusaeed.rytmo.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abusaeed.rytmo.domain.DataType
import com.abusaeed.rytmo.domain.Load
import com.abusaeed.rytmo.domain.Sample
import com.abusaeed.rytmo.domain.Sources
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
fun ActivityScreen(state: HomeState, profile: Profile, openSettings: () -> Unit) {
    val zone = ZoneId.systemDefault()
    fun readings(type: DataType) = state.today?.readings?.get(type).orEmpty()
    val heart = Sources.preferred(readings(DataType.HEART_RATE))
    val max = Load.maxHeartRate(profile.age)

    Title(tr("Activity", "অ্যাক্টিভিটি"))

    Panel {
        Heading(tr("Load, 0–21 (draft)", "লোড, ০–২১ (খসড়া)"))
        val result = max?.let { Load.compute(heart, it) }
        if (max == null) {
            Muted(tr("Heart rate zones depend on your age.", "হার্ট রেট জোন বয়সের ওপর নির্ভর করে।"))
            Button(onClick = openSettings) { Text(tr("Add your age", "বয়স দিন")) }
        } else if (result == null) {
            Muted(tr("No heart rate readings today.", "আজ হার্ট রেটের রিডিং নেই।"))
        } else {
            Text(decimal(result.load), fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Palette.Coral)
            Bar((result.load / Load.SCALE).toFloat(), Palette.Coral)
            (5 downTo 1).forEach { zoneNumber ->
                val low = (max * (0.4 + zoneNumber * 0.1)).roundToInt()
                Line(
                    tr("Zone $zoneNumber", "জোন $zoneNumber"),
                    hm(result.zoneMinutes[zoneNumber - 1]),
                    tr("from $low bpm", "$low bpm থেকে"),
                )
            }
        }
    }

    if (max != null) {
        val periods = Load.activePeriods(heart, max)
        Panel {
            Heading(tr("Raised heart rate", "হার্ট রেট বেশি ছিল"))
            if (periods.isEmpty()) Muted(tr("No stretch of 10 minutes or more today.", "আজ ১০ মিনিট বা বেশি এমন সময় নেই।"))
            periods.forEach {
                Line(
                    "${clock(it.start)} – ${clock(it.end)}",
                    "${it.averageHr} bpm",
                    tr("highest ${it.maxHr}", "সর্বোচ্চ ${it.maxHr}"),
                )
            }
            Muted(tr("Probably exercise or heavy work. Telling walking, running and cycling apart comes later.", "সম্ভবত ব্যায়াম বা ভারী কাজ। হাঁটা, দৌড় আর সাইকেল আলাদা করা পরে যোগ হবে।"))
        }
    }

    Steps(readings(DataType.STEPS), zone)

    Panel {
        Heading(tr("Today", "আজ"))
        Sources.preferred(readings(DataType.EXERCISE)).forEach {
            Line(tr("Exercise", "ব্যায়াম"), tr("${it.value.roundToInt()} min", "${it.value.roundToInt()} মিনিট"), "${clock(it.time)} · ${appName(it.source)}")
        }
        val kcal = Sources.preferredTotal(readings(DataType.ACTIVE_KCAL))
        val distance = Sources.preferredTotal(readings(DataType.DISTANCE))
        Line(
            tr("Active calories", "অ্যাক্টিভ ক্যালরি"),
            if (kcal.isEmpty()) "—" else "${kcal.sumOf { it.value }.roundToInt()} kcal",
            kcal.firstOrNull()?.let { appName(it.source) },
        )
        Line(
            tr("Distance", "দূরত্ব"),
            if (distance.isEmpty()) "—" else "${decimal(distance.sumOf { it.value } / 1000)} km",
            distance.firstOrNull()?.let { appName(it.source) },
        )
    }
}

@Composable
private fun Steps(samples: List<Sample>, zone: ZoneId) {
    val bySource = samples.groupBy { it.source }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    Panel {
        Heading(tr("Steps", "পদক্ষেপ"))
        if (bySource.isEmpty()) {
            Muted(tr("No data", "ডেটা নেই"))
            return@Panel
        }
        val source = chosen?.takeIf { it in bySource } ?: Sources.preferredTotal(samples).first().source
        val list = bySource.getValue(source)
        val total = list.sumOf { it.value }.toLong()
        Text(number(total), fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Palette.Amber)
        Bar(total / 8000f, Palette.Amber)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            bySource.forEach { (name, records) ->
                FilterChip(
                    selected = name == source,
                    onClick = { chosen = name },
                    label = { Text("${appName(name)} ${number(records.sumOf { it.value }.toLong())}") },
                )
            }
        }
        val byHour = list.groupBy { it.time.atZone(zone).hour }
        BarChart(
            (0..23).map { hour -> byHour[hour]?.sumOf { it.value } },
            (0..23).map { if (it % 6 == 0) "$it" else "" },
            Palette.Amber,
            tr("Steps by hour", "ঘণ্টাভিত্তিক পদক্ষেপ"),
        )
        Muted(tr("Each app counts separately. They are never added together.", "প্রতিটা অ্যাপ আলাদা গোনে। কখনো যোগ করা হয় না।"))
    }
}
