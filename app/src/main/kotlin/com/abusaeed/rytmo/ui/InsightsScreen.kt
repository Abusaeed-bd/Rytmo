package com.abusaeed.rytmo.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.abusaeed.rytmo.data.LogEntity
import com.abusaeed.rytmo.domain.Cycle
import com.abusaeed.rytmo.domain.DaySummary
import com.abusaeed.rytmo.domain.Effect
import com.abusaeed.rytmo.domain.Habits
import com.abusaeed.rytmo.domain.Metric
import com.abusaeed.rytmo.domain.Recovery
import com.abusaeed.rytmo.domain.RecoveryScore
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

@Composable
fun habitName(tag: String): String = when (tag) {
    "caffeine" -> tr("Tea/coffee after 4 PM", "বিকেল ৪টার পর চা/কফি")
    "heavy_meal" -> tr("Late heavy meal", "রাতে ভারী খাবার")
    "late_screen" -> tr("Phone late at night", "রাত জেগে ফোন")
    "stress" -> tr("Stressful day", "চাপের দিন")
    "nap" -> tr("Daytime nap", "দিনে ঘুম")
    "exercise" -> tr("Exercise", "ব্যায়াম")
    "sick" -> tr("Felt unwell", "শরীর খারাপ")
    else -> tr("None of these", "কোনোটাই না")
}

@Composable
fun InsightsScreen(state: HomeState, profile: Profile, notes: Notes, viewModel: HomeViewModel) {
    Title(tr("Insights", "বিশ্লেষণ"))
    Journal(notes, viewModel)
    Effects(Habits.effects(notes.journal, state.days), notes)
    Trends(state.days, profile)
    QuickLog(notes, viewModel)
    if (profile.trackCycle) CyclePanel(notes, viewModel)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Journal(notes: Notes, viewModel: HomeViewModel) {
    val today = LocalDate.now()
    var back by rememberSaveable { mutableStateOf(0L) }
    val date = today.minusDays(back)
    Panel {
        Heading(tr("Journal", "জার্নাল"))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { back += 1 }, enabled = back < 7) { Text("‹") }
            Text(if (back == 0L) tr("Today", "আজ") else DAY.format(date), Modifier.weight(1f).padding(horizontal = 12.dp))
            OutlinedButton(onClick = { back -= 1 }, enabled = back > 0) { Text("›") }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (Habits.TAGS + Habits.NONE).forEach { tag ->
                FilterChip(
                    selected = tag in notes.journal[date].orEmpty(),
                    onClick = { viewModel.toggleHabit(date, tag) },
                    label = { Text(habitName(tag)) },
                )
            }
        }
    }
}

@Composable
private fun Effects(effects: List<Effect>, notes: Notes) {
    Panel {
        Heading(tr("What goes with what", "কোনটার সাথে কী বদলায়"))
        if (effects.isEmpty()) {
            Muted(
                tr(
                    "Fill in the journal daily. A habit needs ${Habits.MIN_DAYS} days with it and ${Habits.MIN_DAYS} without before anything is shown. ${notes.journal.size} days filled so far.",
                    "প্রতিদিন জার্নাল পূরণ করুন। কোনো অভ্যাসসহ ${Habits.MIN_DAYS} দিন আর ছাড়া ${Habits.MIN_DAYS} দিন হলে ফল দেখাবে। এ পর্যন্ত ${notes.journal.size} দিন।",
                ),
            )
        }
        effects.forEach { effect ->
            val difference = effect.with - effect.without
            val size = abs(difference).roundToInt()
            val what = when (effect.metric) {
                Metric.HRV -> "HRV $size ms"
                Metric.SLEEP_HR -> tr("sleeping heart rate $size bpm", "ঘুমের হার্ট রেট $size bpm")
                Metric.ASLEEP -> tr("sleep $size min", "ঘুম $size মিনিট")
            }
            val direction = if (difference > 0) tr("higher", "বেশি") else tr("lower", "কম")
            Line(
                habitName(effect.tag),
                "$what $direction",
                tr("${effect.daysWith} days with, ${effect.daysWithout} without", "${effect.daysWith} দিন সহ, ${effect.daysWithout} দিন ছাড়া"),
            )
        }
        if (effects.isNotEmpty()) Muted(tr("These go together. That does not prove one causes the other.", "এগুলো একসাথে ঘটেছে। একটা অন্যটার কারণ, তা প্রমাণ হয় না।"))
    }
}

@Composable
private fun Trends(days: List<DaySummary>, profile: Profile) {
    var length by rememberSaveable { mutableStateOf(7) }
    val today = LocalDate.now()
    val dates = (length - 1 downTo 0).map { today.minusDays(it.toLong()) }
    val byDate = days.associateBy { it.date }
    val labels = dates.mapIndexed { i, date -> if (length == 7 || (dates.size - 1 - i) % 7 == 0) date.dayOfMonth.toString() else "" }

    Panel {
        Heading(tr("Trends", "ধারা"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(7, 30).forEach {
                FilterChip(selected = length == it, onClick = { length = it }, label = { Text(tr("$it days", "$it দিন")) })
            }
        }
        @Composable
        fun chart(name: String, color: androidx.compose.ui.graphics.Color, values: List<Double?>) {
            if (values.all { it == null }) return
            Muted(tr("$name · average ${values.filterNotNull().average().roundToInt()}", "$name · গড় ${values.filterNotNull().average().roundToInt()}"))
            BarChart(values, labels, color, name, showValues = length == 7)
        }
        chart(tr("Recovery", "রিকভারি"), Palette.Amber, dates.map { date ->
            (RecoveryScore.compute(date, days, profile.sleepNeedMin) as? Recovery.Ready)?.score?.toDouble()
        })
        chart(tr("Sleep (minutes)", "ঘুম (মিনিট)"), Palette.Indigo, dates.map { byDate[it]?.asleepMin?.toDouble() })
        chart("HRV (ms)", Palette.Mint, dates.map { byDate[it]?.hrvMs })
        chart(tr("Sleeping heart rate", "ঘুমের হার্ট রেট"), Palette.Coral, dates.map { byDate[it]?.sleepHr })
        chart(tr("Load", "লোড"), Palette.Coral, dates.map { byDate[it]?.load })
        chart(tr("Steps", "পদক্ষেপ"), Palette.Amber, dates.map { byDate[it]?.steps?.toDouble() })
        Muted(tr("A missing day stays empty. It is not counted as zero.", "যে দিনের ডেটা নেই সেটা ফাঁকা থাকে, শূন্য ধরা হয় না।"))
    }
}

private enum class Kind(val type: String, val range: ClosedFloatingPointRange<Double>) {
    FOOD("food", 0.0..5000.0),
    WEIGHT("weight", 20.0..300.0),
    GLUCOSE("glucose", 1.0..40.0),
}

@Composable
private fun kindName(type: String) = when (type) {
    "food" -> tr("Food", "খাবার")
    "water" -> tr("Water", "পানি")
    "weight" -> tr("Weight", "ওজন")
    "glucose" -> tr("Glucose", "গ্লুকোজ")
    else -> tr("Period started", "মাসিক শুরু")
}

private fun amount(log: LogEntity): String = when (log.type) {
    "food" -> if (log.value > 0) "${log.value.roundToInt()} kcal" else "—"
    "water" -> "${log.value.roundToInt()} ml"
    "weight" -> "${decimal(log.value)} kg"
    "glucose" -> "${decimal(log.value)} mmol/L"
    else -> ""
}

private fun dateOf(log: LogEntity): LocalDate = Instant.ofEpochMilli(log.time).atZone(ZoneId.systemDefault()).toLocalDate()

@Composable
private fun QuickLog(notes: Notes, viewModel: HomeViewModel) {
    var kind by rememberSaveable { mutableStateOf(Kind.FOOD) }
    var text by rememberSaveable { mutableStateOf("") }
    var number by rememberSaveable { mutableStateOf("") }
    val today = LocalDate.now()
    val logs = notes.logs.filter { it.type != "period" }
    val water = logs.filter { it.type == "water" && dateOf(it) == today }.sumOf { it.value }.roundToInt()
    val food = logs.filter { it.type == "food" && dateOf(it) == today }.sumOf { it.value }.roundToInt()

    Panel {
        Heading(tr("Log", "লিখে রাখুন"))
        Line(tr("Water today", "আজকের পানি"), "$water ml", color = Palette.Indigo)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { viewModel.addLog("water", 250.0) }) { Text("+ 250 ml") }
            OutlinedButton(onClick = { viewModel.addLog("water", 500.0) }) { Text("+ 500 ml") }
        }
        Line(tr("Food today", "আজকের খাবার"), "$food kcal", tr("Only what you typed in", "শুধু যা লিখেছেন"))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Kind.entries.forEach {
                FilterChip(selected = kind == it, onClick = { kind = it; number = ""; text = "" }, label = { Text(kindName(it.type)) })
            }
        }
        if (kind == Kind.FOOD) {
            OutlinedTextField(text, { text = it.take(80) }, Modifier.fillMaxWidth(), label = { Text(tr("What did you eat?", "কী খেলেন?")) }, singleLine = true)
        }
        OutlinedTextField(
            number,
            { number = it.take(7) },
            Modifier.fillMaxWidth(),
            label = {
                Text(
                    when (kind) {
                        Kind.FOOD -> tr("Calories, if you know", "ক্যালরি, জানা থাকলে")
                        Kind.WEIGHT -> "kg"
                        Kind.GLUCOSE -> "mmol/L"
                    },
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
        )
        val value = if (number.isBlank() && kind == Kind.FOOD) 0.0 else number.replace(',', '.').toDoubleOrNull()
        val valid = value != null && value in kind.range && (kind != Kind.FOOD || text.isNotBlank())
        Button(
            onClick = {
                viewModel.addLog(kind.type, value!!, text.trim())
                number = ""
                text = ""
            },
            enabled = valid,
        ) { Text(tr("Save", "সেভ")) }

        logs.take(10).forEach { log ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (log.note.isBlank()) kindName(log.type) else log.note)
                    Muted("${DAY.format(dateOf(log))} · ${clock(Instant.ofEpochMilli(log.time))} · ${amount(log)}")
                }
                TextButton(onClick = { viewModel.removeLog(log.id) }) { Text(tr("Delete", "মুছুন")) }
            }
        }
    }
}

@Composable
private fun CyclePanel(notes: Notes, viewModel: HomeViewModel) {
    val context = LocalContext.current
    val today = LocalDate.now()
    val periods = notes.logs.filter { it.type == "period" }
    val estimate = Cycle.estimate(periods.map(::dateOf), today)
    Panel {
        Heading(tr("Cycle", "মাসিক চক্র"))
        if (estimate == null) {
            Muted(tr("Add the day your last period started.", "শেষ মাসিক যেদিন শুরু হয়েছিল সেটা যোগ করুন।"))
        } else {
            Line(tr("Day of cycle", "চক্রের দিন"), "${estimate.dayOfCycle}")
            Line(
                tr("Next period, estimated", "পরের মাসিক, আনুমানিক"),
                DAY.format(estimate.nextStart),
                if (estimate.measured) tr("from your usual ${estimate.usualLength} days", "আপনার গড় ${estimate.usualLength} দিন ধরে")
                else tr("assuming 28 days until more are recorded", "আরও তথ্য না থাকায় ২৮ দিন ধরা হয়েছে"),
            )
            Muted(tr("A calendar estimate only. Do not use it to prevent pregnancy.", "শুধু ক্যালেন্ডারের আন্দাজ। গর্ভনিরোধের জন্য ব্যবহার করবেন না।"))
        }
        OutlinedButton(onClick = {
            DatePickerDialog(
                context,
                { _, year, month, dayOfMonth ->
                    val date = LocalDate.of(year, month + 1, dayOfMonth)
                    if (!date.isAfter(today)) {
                        viewModel.addLog("period", 0.0, time = date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant())
                    }
                },
                today.year, today.monthValue - 1, today.dayOfMonth,
            ).show()
        }) { Text(tr("Add period start date", "মাসিক শুরুর তারিখ যোগ করুন")) }
        periods.take(4).forEach { log ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(DAY.format(dateOf(log)), Modifier.weight(1f))
                TextButton(onClick = { viewModel.removeLog(log.id) }) { Text(tr("Delete", "মুছুন")) }
            }
        }
    }
}
