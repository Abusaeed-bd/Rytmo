package com.abusaeed.rytmo.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.abusaeed.rytmo.data.CalendarEntry
import com.abusaeed.rytmo.data.CalendarSource
import com.abusaeed.rytmo.data.Settings
import com.abusaeed.rytmo.domain.StressDay
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val WEEKDAY_NAME = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)

/** What was on the calendar in the touched hour, and in the hardest hours of the week. */
@Composable
fun StressCalendar(map: List<StressDay>, picked: Pair<Int, Int>?) {
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    var version by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { version++ }
    var wanted by remember(version) { mutableStateOf(settings.stressCalendar) }
    val on = wanted && remember(version, wanted) { CalendarSource.allowed(context) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        settings.stressCalendar = granted
        version++
    }

    if (!on) {
        TextButton(onClick = {
            if (CalendarSource.allowed(context)) {
                settings.stressCalendar = true
                version++
            } else {
                ask.launch(Manifest.permission.READ_CALENDAR)
            }
        }) { Text(tr("Show what was on my calendar", "ক্যালেন্ডারে কী ছিল দেখান")) }
        Muted(tr("Event names are only shown here. They are not saved or sent.", "ইভেন্টের নাম শুধু এখানে দেখায়। জমা রাখা বা পাঠানো হয় না।"))
        return
    }

    val zone = ZoneId.systemDefault()
    fun startOf(row: Int, hour: Int) = map[row].date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
    val events by produceState(emptyList<CalendarEntry>(), map, version) {
        value = withContext(Dispatchers.IO) {
            CalendarSource.between(context, startOf(0, 0), startOf(map.lastIndex, 23) + 3_600_000)
        }
    }
    val unnamed = tr("Untitled event", "নামহীন ইভেন্ট")
    fun during(row: Int, hour: Int): String? {
        val from = startOf(row, hour)
        return events.filter { it.begin < from + 3_600_000 && it.end > from }
            .map { it.title.ifBlank { unnamed } }
            .distinct()
            .takeIf { it.isNotEmpty() }
            ?.joinToString(", ")
    }

    if (picked != null) {
        Text(
            during(picked.first, picked.second) ?: tr("Nothing on the calendar then", "ওই সময়ে ক্যালেন্ডারে কিছু নেই"),
            Modifier.padding(top = 4.dp), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        )
    }

    // The three hardest hours that were above calm.
    val hardest = map.indices.flatMap { row -> (0..23).mapNotNull { hour -> map[row].hours[hour]?.let { Triple(row, hour, it) } } }
        .filter { it.third > 30 }
        .sortedByDescending { it.third }
        .take(3)
    if (hardest.isNotEmpty()) {
        Text(tr("Hardest hours this week", "সপ্তাহের বেশি চাপের ঘণ্টা"), Modifier.padding(top = 10.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        hardest.forEach { (row, hour, value) ->
            Line(
                "${WEEKDAY_NAME.format(map[row].date)} · ${clock(hour * 60)}",
                "${value.roundToInt()}",
                during(row, hour) ?: tr("Nothing on the calendar", "ক্যালেন্ডারে কিছু নেই"),
            )
        }
    }
    TextButton(onClick = {
        settings.stressCalendar = false
        wanted = false
    }) { Text(tr("Hide the calendar", "ক্যালেন্ডার লুকান")) }
}
