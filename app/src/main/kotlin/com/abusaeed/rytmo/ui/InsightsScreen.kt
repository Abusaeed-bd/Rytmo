package com.abusaeed.rytmo.ui

import android.app.DatePickerDialog
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abusaeed.rytmo.data.LogEntity
import com.abusaeed.rytmo.domain.Cycle
import com.abusaeed.rytmo.domain.DaySummary
import com.abusaeed.rytmo.domain.Effect
import com.abusaeed.rytmo.domain.EnergyUnit
import com.abusaeed.rytmo.domain.Habits
import com.abusaeed.rytmo.domain.Metric
import com.abusaeed.rytmo.domain.Recovery
import com.abusaeed.rytmo.domain.RecoveryScore
import com.abusaeed.rytmo.domain.Units
import com.abusaeed.rytmo.domain.WeightUnit
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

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
fun InsightsScreen(state: HomeState, profile: Profile, notes: Notes, viewModel: HomeViewModel, openCoach: () -> Unit) {
    var part by rememberSaveable { mutableStateOf(0) }
    Rise(0) { CoachDoor(openCoach) }
    Rise(0) { AskCard(state, profile, notes, viewModel) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(tr("Trends", "ধারা"), tr("Your body", "আপনার শরীর"), tr("Habits", "অভ্যাস")).forEachIndexed { i, name ->
            FilterChip(
                selected = part == i,
                onClick = { part = i },
                label = { Text(name, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, maxLines = 1) },
                modifier = Modifier.weight(1f),
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Palette.Brand, selectedLabelColor = Palette.OnBrand),
            )
        }
    }
    when (part) {
        0 -> {
            Rise(0) { Trends(state.days, profile) }
            Rise(1) { CompareCard(state.days, profile) }
            Rise(2) { ReportCard(state.days, profile) }
        }
        1 -> {
            Rise(0) { ForecastCard(state.days, profile) }
            Rise(1) { BodyModelCard(state.days, profile) }
            Rise(2) { BodyClockCard(state.days) }
            Rise(3) { StressMapCard(state, viewModel) }
        }
        else -> {
            Rise(0) { Journal(notes, viewModel) }
            Rise(1) { ExperimentCard(state.days, notes, viewModel) }
            Rise(2) { Effects(Habits.effects(notes.journal, state.days), notes) }
            Rise(3) { Water(notes, viewModel) }
            Rise(4) { QuickLog(notes, viewModel, profile.age) }
            if (profile.trackCycle) Rise(5) { CyclePanel(notes, viewModel) }
        }
    }
}

private fun habitGlyph(tag: String) = when (tag) {
    "caffeine" -> Glyph.WINDDOWN
    "heavy_meal" -> Glyph.FOOD
    "late_screen" -> Glyph.PHONE
    "stress" -> Glyph.FACE
    "nap" -> Glyph.INBED
    "exercise" -> Glyph.ACTIVITY
    "sick" -> Glyph.HEART
    else -> Glyph.COACH
}

@Composable
private fun Journal(notes: Notes, viewModel: HomeViewModel) {
    val today = LocalDate.now()
    var back by rememberSaveable { mutableStateOf(0L) }
    val date = today.minusDays(back)
    TintCard {
        CardHead(tr("Journal", "জার্নাল"), Glyph.JOURNAL, Palette.Brand) {
            val filled = notes.journal.size
            Pill(tr("$filled days filled", "$filled দিন পূরণ"), Palette.Brand)
        }
        Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { back += 1 }, enabled = back < 7) { Text("‹") }
            Text(
                if (back == 0L) tr("Today", "আজ") else DAY.format(date),
                Modifier.weight(1f), fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            )
            OutlinedButton(onClick = { back -= 1 }, enabled = back > 0) { Text("›") }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (Habits.TAGS + Habits.NONE).chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { tag ->
                        Habit(tag, tag in notes.journal[date].orEmpty(), Modifier.weight(1f)) { viewModel.toggleHabit(date, tag) }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Habit(tag: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(if (on) Palette.Brand.copy(alpha = 0.18f) else Color.Transparent)
            .border(1.dp, if (on) Palette.Brand else Palette.Line, shape)
            .toggleable(value = on, role = Role.Checkbox, onValueChange = { onClick() })
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ArtIcon(habitGlyph(tag), if (on) Palette.Brand else Palette.Muted, 24.dp, play = if (on) Play.LOOP else Play.STILL)
        Text(habitName(tag), fontSize = 12.sp, lineHeight = 16.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun Effects(effects: List<Effect>, notes: Notes) {
    TintCard {
        CardHead(tr("What goes with what", "কোনটার সাথে কী বদলায়"), Glyph.LINK, Palette.Hrv)
        if (effects.isEmpty()) {
            GrowBar(notes.journal.size / (Habits.MIN_DAYS * 2f), Palette.Brand)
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

private class Series(
    val name: String,
    val color: Color,
    val values: List<Double?>,
    val unit: String = "",
    val format: (Double) -> String = { it.roundToInt().toString() },
)

@OptIn(ExperimentalLayoutApi::class)
private val TREND_DAY = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)

@Composable
private fun Trends(days: List<DaySummary>, profile: Profile) {
    // 0 stands for the current calendar week.
    var length by rememberSaveable { mutableStateOf(7) }
    var metric by rememberSaveable { mutableStateOf(0) }
    val today = LocalDate.now()
    val weekStart = today.with(TemporalAdjusters.previousOrSame(LocalPrefs.current.weekStart))
    val dates = if (length == 0) {
        (0L..6L).map { weekStart.plusDays(it) }
    } else {
        (length - 1 downTo 0).map { today.minusDays(it.toLong()) }
    }
    val byDate = days.associateBy { it.date }
    val short = dates.size <= 7
    val labels = dates.mapIndexed { i, date -> if (short || (dates.size - 1 - i) % 7 == 0) date.dayOfMonth.toString() else "" }

    val all = listOf(
        Series(tr("Recovery", "রিকভারি"), Palette.Good, dates.map { date ->
            (RecoveryScore.compute(date, days, profile.sleepNeedMin) as? Recovery.Ready)?.score?.toDouble()
        }),
        Series(tr("Sleep", "ঘুম"), Palette.Sleep, dates.map { byDate[it]?.asleepMin?.let { min -> min / 60.0 } }, tr("h", "ঘণ্টা"), ::decimal),
        Series("HRV", Palette.Hrv, dates.map { byDate[it]?.hrvMs }, "ms"),
        Series(tr("Sleeping heart", "ঘুমের হার্ট"), Palette.Heart, dates.map { byDate[it]?.sleepHr }, "bpm"),
        Series(tr("Load", "লোড"), Palette.MoveDeep, dates.map { byDate[it]?.load }, "", ::decimal),
        Series(tr("Steps", "পদক্ষেপ"), Palette.Move, dates.map { byDate[it]?.steps?.toDouble() }),
    )
    val series = all[metric.coerceIn(0, all.lastIndex)]

    TintCard(series.color) {
        CardHead(tr("Trends", "ধারা"), Glyph.TREND, series.color)
        FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            all.forEachIndexed { i, item ->
                FilterChip(
                    selected = i == metric,
                    onClick = { metric = i },
                    label = { Text(item.name) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = item.color, selectedLabelColor = Palette.OnBrand),
                )
            }
        }
        val known = series.values.filterNotNull()
        Row(verticalAlignment = Alignment.Bottom) {
            BigValue(if (known.isEmpty()) "—" else series.format(known.average()), series.unit, series.color, 34)
            Text(tr("  average", "  গড়"), Modifier.padding(bottom = 6.dp), color = Palette.Muted, fontSize = 13.sp)
        }
        if (known.isEmpty()) {
            Muted(tr("No data for these days.", "এই দিনগুলোর ডেটা নেই।"))
        } else {
            BarChart(
                series.values, labels, series.color, series.name, showValues = short,
                // Recovery keeps its status colours, day by day.
                colors = if (metric == 0) series.values.map { value ->
                    value?.let {
                        when {
                            it >= 67 -> Palette.Good
                            it >= 34 -> Palette.Warn
                            else -> Palette.Bad
                        }
                    } ?: Palette.Line
                } else null,
                format = series.format,
                detail = { i ->
                    val value = series.values[i]?.let { "${series.format(it)} ${series.unit}".trim() } ?: tr("no data", "ডেটা নেই")
                    "${TREND_DAY.format(dates[i])} · $value"
                },
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 7, 30).forEach {
                FilterChip(
                    selected = length == it,
                    onClick = { length = it },
                    label = { Text(if (it == 0) tr("This week", "এই সপ্তাহ") else tr("$it days", "$it দিন")) },
                )
            }
        }
        Muted(tr("A missing day stays empty. It is not counted as zero.", "যে দিনের ডেটা নেই সেটা ফাঁকা থাকে, শূন্য ধরা হয় না।"))
    }
}

/** A glass that fills as water is logged. The level is full at 2 litres. */
@Composable
private fun Water(notes: Notes, viewModel: HomeViewModel) {
    val today = LocalDate.now()
    val water = notes.logs.filter { it.type == "water" && dateOf(it) == today }.sumOf { it.value }.roundToInt()
    val level by animateFloatAsState((water / 2000f).coerceIn(0f, 1f), tween(900), label = "level")
    val wave = rememberInfiniteTransition(label = "water")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "wave")
    val color = Palette.Oxygen
    TintCard(color) {
        CardHead(tr("Water today", "আজকের পানি"), Glyph.WATER, color) {
            BigValue("$water", "ml", color, 26)
        }
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Canvas(Modifier.size(52.dp, 72.dp)) {
                val inset = size.width * 0.14f
                val glass = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width - inset, size.height)
                    lineTo(inset, size.height)
                    close()
                }
                if (level > 0f) {
                    val surface = size.height * (1f - level * 0.92f)
                    val fill = Path().apply {
                        moveTo(0f, size.height)
                        var x = 0f
                        while (x <= size.width) {
                            lineTo(x, surface + sin((x / size.width + wave.value) * 2 * PI.toFloat()) * 3.dp.toPx())
                            x += 4f
                        }
                        lineTo(size.width, size.height)
                        close()
                    }
                    clipPath(glass) { drawPath(fill, color) }
                }
                drawPath(glass, Palette.Muted, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
            }
            Button(
                onClick = { viewModel.addLog("water", 250.0) },
                Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Palette.OnBrand),
            ) { Text("+ 250 ml") }
            OutlinedButton(onClick = { viewModel.addLog("water", 500.0) }, Modifier.weight(1f)) { Text("+ 500 ml") }
        }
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

private fun amount(log: LogEntity, prefs: Prefs): String = when (log.type) {
    "food" -> if (log.value > 0) energyText(log.value, prefs.energyUnit) else "—"
    "water" -> "${log.value.roundToInt()} ml"
    "weight" -> weightText(log.value, prefs.weightUnit)
    "glucose" -> "${decimal(log.value)} mmol/L"
    else -> ""
}

private fun dateOf(log: LogEntity): LocalDate = Instant.ofEpochMilli(log.time).atZone(ZoneId.systemDefault()).toLocalDate()

@Composable
private fun QuickLog(notes: Notes, viewModel: HomeViewModel, age: Int) {
    var kind by rememberSaveable { mutableStateOf(Kind.FOOD) }
    var text by rememberSaveable { mutableStateOf("") }
    var number by rememberSaveable { mutableStateOf("") }
    val today = LocalDate.now()
    val prefs = LocalPrefs.current
    val logs = notes.logs.filter { it.type in listOf("food", "water", "weight", "glucose") }
    val food = logs.filter { it.type == "food" && dateOf(it) == today }.sumOf { it.value }

    TintCard {
        CardHead(tr("Log", "লিখে রাখুন"), Glyph.FOOD, Palette.Move)
        Line(tr("Food today", "আজকের খাবার"), energyText(food, prefs.energyUnit), tr("Only what you typed in", "শুধু যা লিখেছেন"))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Kind.entries.forEach {
                FilterChip(selected = kind == it, onClick = { kind = it; number = ""; text = "" }, label = { Text(kindName(it.type)) })
            }
        }
        if (kind == Kind.FOOD) {
            OutlinedTextField(text, { text = it.take(80) }, Modifier.fillMaxWidth(), label = { Text(tr("What did you eat?", "কী খেলেন?")) }, singleLine = true)
            FoodFromPhoto(age) { kcal, name -> viewModel.addLog("food", kcal, name) }
        }
        OutlinedTextField(
            number,
            { number = it.take(7) },
            Modifier.fillMaxWidth(),
            label = {
                Text(
                    when (kind) {
                        Kind.FOOD ->
                            if (prefs.energyUnit == EnergyUnit.KCAL) tr("Calories, if you know", "ক্যালরি, জানা থাকলে")
                            else tr("kJ, if you know", "kJ, জানা থাকলে")
                        Kind.WEIGHT -> if (prefs.weightUnit == WeightUnit.KG) "kg" else "lb"
                        Kind.GLUCOSE -> "mmol/L"
                    },
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
        )
        val typed = if (number.isBlank() && kind == Kind.FOOD) 0.0 else number.replace(',', '.').toDoubleOrNull()
        // Stored in kcal and kg whatever unit is shown.
        val value = typed?.let {
            when (kind) {
                Kind.FOOD -> Units.kilocalories(it, prefs.energyUnit)
                Kind.WEIGHT -> Units.kilograms(it, prefs.weightUnit)
                Kind.GLUCOSE -> it
            }
        }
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
                    Muted("${DAY.format(dateOf(log))} · ${clock(Instant.ofEpochMilli(log.time))} · ${amount(log, prefs)}")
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
    TintCard(Palette.Heart) {
        CardHead(tr("Cycle", "মাসিক চক্র"), Glyph.CYCLE, Palette.Heart)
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
