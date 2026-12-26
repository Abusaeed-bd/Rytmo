package com.abusaeed.rytmo.ui

import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abusaeed.rytmo.domain.BodyClock
import com.abusaeed.rytmo.domain.BodyModel
import com.abusaeed.rytmo.domain.Change
import com.abusaeed.rytmo.domain.Compare
import com.abusaeed.rytmo.domain.DaySummary
import com.abusaeed.rytmo.domain.Experiment
import com.abusaeed.rytmo.domain.Experiments
import com.abusaeed.rytmo.domain.Forecasting
import com.abusaeed.rytmo.domain.Measure
import com.abusaeed.rytmo.domain.Metric
import com.abusaeed.rytmo.domain.Response
import com.abusaeed.rytmo.domain.StressMap
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val WEEKDAY = DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH)

@Composable
fun measureName(measure: Measure): String = when (measure) {
    Measure.RECOVERY -> tr("Recovery", "রিকভারি")
    Measure.ASLEEP -> tr("Sleep", "ঘুম")
    Measure.HRV -> "HRV"
    Measure.SLEEP_HR -> tr("Sleeping heart rate", "ঘুমের হার্ট রেট")
    Measure.LOAD -> tr("Load", "লোড")
    Measure.STEPS -> tr("Steps", "পদক্ষেপ")
}

@Composable
fun measureValue(measure: Measure, value: Double): String = when (measure) {
    Measure.ASLEEP -> hm(value.roundToInt())
    Measure.HRV -> "${value.roundToInt()} ms"
    Measure.SLEEP_HR -> "${value.roundToInt()} bpm"
    Measure.LOAD -> decimal(value)
    Measure.RECOVERY, Measure.STEPS -> "${value.roundToInt()}"
}

private fun scoreColor(score: Int): Color = when {
    score >= 67 -> Palette.Good
    score >= 34 -> Palette.Warn
    else -> Palette.Bad
}

// Comparison

/** Green or amber only where one direction is plainly better. */
private fun changeColor(change: Change): Color {
    val now = change.now ?: return Palette.Muted
    val before = change.before ?: return Palette.Muted
    val better = when (change.measure) {
        Measure.RECOVERY, Measure.ASLEEP, Measure.HRV -> now - before
        Measure.SLEEP_HR -> before - now
        Measure.LOAD, Measure.STEPS -> return Palette.Brand
    }
    return if (abs(better) < 0.5) Palette.Muted else if (better > 0) Palette.Good else Palette.Warn
}

@Composable
fun CompareCard(days: List<DaySummary>, profile: Profile) {
    var length by rememberSaveable { mutableStateOf(30) }
    val changes = remember(days, length, profile.sleepNeedMin) {
        Compare.windows(LocalDate.now(), days, length, profile.sleepNeedMin)
    }
    TintCard {
        CardHead(tr("Compare", "তুলনা"), Glyph.COMPARE, Palette.Brand)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = length == 30, onClick = { length = 30 }, label = { Text(tr("Month", "মাস")) })
            FilterChip(selected = length == 90, onClick = { length = 90 }, label = { Text(tr("3 months", "৩ মাস")) })
        }
        Muted(tr("The last $length days against the $length days before.", "শেষ $length দিন, তার আগের $length দিনের সাথে।"))
        changes.forEach { change ->
            val now = change.now
            val before = change.before
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(measureName(change.measure), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Muted(
                        if (before != null) {
                            tr("before: ", "আগে: ") + measureValue(change.measure, before)
                        } else {
                            tr(
                                "earlier days with data: ${change.beforeDays} of ${Compare.minimum(length)} needed",
                                "আগের ডেটাসহ দিন: ${change.beforeDays}, লাগবে ${Compare.minimum(length)}",
                            )
                        },
                    )
                }
                Text(now?.let { measureValue(change.measure, it) } ?: "—", fontFamily = NumberFont, fontSize = 20.sp)
                val arrow = if (now == null || before == null || abs(now - before) < 0.5) "" else if (now > before) " ↑" else " ↓"
                Text(arrow, color = changeColor(change), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// Forecast

@Composable
fun ForecastCard(days: List<DaySummary>, profile: Profile) {
    val need = profile.sleepNeedMin
    val outlook = remember(days, need) {
        Forecasting.tomorrow(LocalDate.now(), days, need, listOf(need - 120, need - 60, need))
    }
    TintCard {
        CardHead(tr("Tomorrow, if you sleep…", "আগামীকাল, যদি ঘুমান…"), Glyph.TODAY, Palette.Energy)
        if (outlook == null) {
            Muted(
                tr(
                    "Needs a working Recovery score (14 nights) and at least ${Forecasting.MIN_RECENT} of the last 7 nights with HRV and heart rate.",
                    "Recovery স্কোর চালু হতে হবে (১৪ রাত), আর শেষ ৭ রাতের অন্তত ${Forecasting.MIN_RECENT} রাতে HRV ও হার্ট রেট থাকতে হবে।",
                ),
            )
        } else {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                outlook.forEach {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Muted(hm(it.asleepMin))
                        BigValue("${it.likely}", color = scoreColor(it.likely), size = 34)
                        Muted("${it.low}–${it.high}")
                    }
                }
            }
            Muted(
                tr(
                    "A what-if, not a promise. It runs the Recovery formula with your last week's HRV and heart rate; the small numbers use its worst and best night.",
                    "এটা \"যদি\"-র হিসাব, নিশ্চয়তা নয়। শেষ সপ্তাহের HRV ও হার্ট রেট দিয়ে Recovery-র সূত্রই চালানো হয়েছে; ছোট সংখ্যা দুটো সবচেয়ে খারাপ ও ভালো রাত ধরে।",
                ),
                Modifier.padding(top = 8.dp),
            )
        }
    }
}

// The body's own pattern

@Composable
fun BodyModelCard(days: List<DaySummary>, profile: Profile) {
    val need = profile.sleepNeedMin
    val usual = remember(days, need) { BodyModel.usual(LocalDate.now(), days, need) }
    val patterns = remember(days, need) { BodyModel.patterns(LocalDate.now(), days, need, ZoneId.systemDefault()) }
    TintCard {
        CardHead(tr("Your usual", "আপনার স্বাভাবিক"), Glyph.USUAL, Palette.Hrv)
        if (usual.isEmpty()) {
            Muted(tr("Needs ${BodyModel.MIN_DAYS} days of data in the last 28.", "শেষ ২৮ দিনের মধ্যে ${BodyModel.MIN_DAYS} দিনের ডেটা লাগবে।"))
        }
        usual.forEach {
            Line(
                measureName(it.measure),
                "${measureValue(it.measure, it.low)} – ${measureValue(it.measure, it.high)}",
                tr("middle half of ${it.days} days", "${it.days} দিনের মাঝের অর্ধেক"),
            )
        }
        if (patterns.isNotEmpty()) {
            Text(tr("Your Recovery", "আপনার Recovery"), Modifier.padding(top = 12.dp), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            patterns.forEach {
                val name = when (it.response) {
                    Response.ENOUGH_SLEEP -> tr("After enough sleep", "যথেষ্ট ঘুমের পর")
                    Response.EARLY_BED -> tr("After an earlier bed time", "আগে ঘুমাতে গেলে")
                    Response.HARD_DAY -> tr("After a hard day", "বেশি পরিশ্রমের পরদিন")
                }
                Line(
                    name,
                    "${it.with.roundToInt()} " + tr("vs", "বনাম") + " ${it.without.roundToInt()}",
                    tr("${it.daysWith} days, against ${it.daysWithout}", "${it.daysWith} দিন, বনাম ${it.daysWithout} দিন"),
                )
            }
            Muted(tr("These go together. That does not prove a cause.", "এগুলো একসাথে ঘটে। কারণ প্রমাণ হয় না।"))
        }
    }
}

@Composable
fun BodyClockCard(days: List<DaySummary>) {
    val clockOf = remember(days) { BodyClock.of(LocalDate.now(), days, ZoneId.systemDefault()) }
    TintCard {
        CardHead(tr("Your body clock", "আপনার শরীরের ঘড়ি"), Glyph.CLOCK, Palette.Sleep)
        if (clockOf == null) {
            Muted(tr("Needs ${BodyClock.MIN_NIGHTS} nights with sleep times.", "ঘুমের সময়সহ ${BodyClock.MIN_NIGHTS} রাত লাগবে।"))
        } else {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf(tr("Usually asleep", "সাধারণত ঘুমান") to clockOf.bed, tr("Usually up", "সাধারণত ওঠেন") to clockOf.wake).forEach {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Muted(it.first)
                        BigValue(clock(it.second), size = 26)
                    }
                }
            }
            Line(tr("Bed time usually varies by", "ঘুমাতে যাওয়ার সময় সাধারণত এদিক-ওদিক হয়"), hm(clockOf.spread))
            clockOf.weekendShift?.let { shift ->
                val later = shift >= 0
                Line(
                    tr("Friday and Saturday", "শুক্র ও শনিবার"),
                    hm(abs(shift)) + " " + if (later) tr("later", "দেরিতে") else tr("earlier", "আগে"),
                    tr("middle of sleep, against other days", "ঘুমের মাঝামাঝি সময়, অন্য দিনের তুলনায়"),
                )
            }
            Muted(
                tr(
                    "What you usually do, from ${clockOf.nights} nights. For tonight's bed time, see the Sleep tab.",
                    "${clockOf.nights} রাতে আপনি সাধারণত যা করেন। আজ রাতে কখন ঘুমাবেন, তা ঘুম ট্যাবে দেখুন।",
                ),
            )
        }
    }
}

// Stress map

private fun stressColor(value: Double): Color = when {
    value <= 30 -> Palette.Oxygen.copy(alpha = 0.55f)
    value <= 60 -> lerp(Palette.Oxygen.copy(alpha = 0.55f), Palette.Warn, ((value - 30) / 30).toFloat())
    else -> lerp(Palette.Warn, Palette.Bad, ((value - 60) / 20).toFloat().coerceAtMost(1f))
}

@Composable
fun StressMapCard(state: HomeState, viewModel: HomeViewModel) {
    val today = LocalDate.now()
    val first = today.minusDays(6)
    val samples by produceState<List<com.abusaeed.rytmo.domain.Sample>?>(null, state.syncedAt, state.recent) {
        value = viewModel.stressSince(first)
    }
    TintCard {
        CardHead(tr("Stress map", "Stress ম্যাপ"), Glyph.STRESS, Palette.Energy)
        val list = samples ?: return@TintCard
        if (list.isEmpty()) {
            Muted(
                tr(
                    "Stress comes only from the band itself. Read it on the Band screen and it will show here.",
                    "Stress শুধু ব্যান্ড থেকে আসে। Band স্ক্রিন থেকে পড়লে এখানে দেখাবে।",
                ),
            )
            return@TintCard
        }
        val map = remember(list) { StressMap.of(list, ZoneId.systemDefault(), first, today) }
        val line = Palette.Line
        val description = tr("Stress by hour for seven days", "সাত দিনের ঘণ্টাভিত্তিক stress")
        // The day and the hour under the finger.
        var picked by remember(map) { mutableStateOf<Pair<Int, Int>?>(null) }
        val told = picked?.let { (row, hour) ->
            val value = map[row].hours[hour]
            "${WEEKDAY.format(map[row].date)} · ${hourSpan(hour)} · " + when {
                value == null -> tr("too few readings", "রিডিং কম")
                value <= 30 -> "${value.roundToInt()} " + tr("calm", "শান্ত")
                value <= 60 -> "${value.roundToInt()} " + tr("raised", "বাড়তি")
                else -> "${value.roundToInt()} " + tr("high", "বেশি")
            }
        }
        Readout(told, picked?.let { (row, hour) -> map[row].hours[hour]?.let(::stressColor) } ?: Palette.Energy)
        val ink = Palette.Ink
        Column(Modifier.padding(top = 10.dp).semantics { contentDescription = description }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            map.forEachIndexed { row, day ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(WEEKDAY.format(day.date), Modifier.width(48.dp), color = Palette.Muted, fontSize = 11.sp)
                    val colors = day.hours.map { hour -> hour?.let(::stressColor) ?: line }
                    val touched = Modifier.scrub { at -> picked = row to (at.x / size.width * 24).toInt().coerceIn(0, 23) }
                    Canvas(Modifier.weight(1f).height(22.dp).then(touched)) {
                        val cell = size.width / 24
                        colors.forEachIndexed { hour, color ->
                            drawRoundRect(color, Offset(hour * cell + 0.5.dp.toPx(), 0f), Size(cell - 1.dp.toPx(), size.height), CornerRadius(3.dp.toPx()))
                            if (picked == row to hour) {
                                drawRoundRect(
                                    ink, Offset(hour * cell, 0f), Size(cell, size.height), CornerRadius(3.dp.toPx()),
                                    style = Stroke(2.dp.toPx()),
                                )
                            }
                        }
                    }
                }
            }
            Row {
                Spacer(Modifier.width(48.dp))
                listOf("12a", "6a", "12p", "6p").forEach { Text(it, Modifier.weight(1f), color = Palette.Muted, fontSize = 10.sp) }
            }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill(tr("Calm", "শান্ত"), Palette.Oxygen)
            Pill(tr("Raised", "বাড়তি"), Palette.Warn)
            Pill(tr("High", "বেশি"), Palette.Bad)
        }
        StressMap.busiestHour(map)?.let { hour ->
            Muted(
                tr("Highest on average around ${clock(hour * 60)}.", "গড়ে সবচেয়ে বেশি থাকে ${clock(hour * 60)}-এর দিকে।"),
                Modifier.padding(top = 6.dp),
            )
        }
        Muted(tr("The band's own number. A blank hour had too few readings.", "সংখ্যাটা ব্যান্ডের নিজের। ফাঁকা ঘণ্টায় যথেষ্ট রিডিং ছিল না।"))
        StressCalendar(map, picked)
    }
}

// Self-experiment

private val IDEAS = listOf("caffeine" to false, "late_screen" to false, "heavy_meal" to false, "exercise" to true, "nap" to false)

@Composable
private fun ideaName(habit: String): String = when (habit) {
    "caffeine" -> tr("No tea/coffee after 4 PM", "বিকেল ৪টার পর চা/কফি নয়")
    "late_screen" -> tr("No phone late at night", "রাত জেগে ফোন নয়")
    "heavy_meal" -> tr("No heavy meal late", "রাতে ভারী খাবার নয়")
    "exercise" -> tr("Exercise every day", "প্রতিদিন ব্যায়াম")
    else -> tr("No daytime nap", "দিনে ঘুম নয়")
}

@Composable
fun ExperimentCard(days: List<DaySummary>, notes: Notes, viewModel: HomeViewModel) {
    val plan by viewModel.experiment.collectAsStateWithLifecycle()
    var idea by rememberSaveable { mutableStateOf(0) }
    var length by rememberSaveable { mutableStateOf(7) }
    TintCard(Palette.Brand) {
        CardHead(tr("Try something", "নিজে পরীক্ষা করুন"), Glyph.EXPERIMENT, Palette.Brand)
        val current = plan
        if (current == null) {
            Muted(
                tr(
                    "Keep one change for a few days and see what your nights do, against the two weeks before.",
                    "একটা পরিবর্তন কয়েক দিন ধরে রাখুন, তারপর দেখুন আগের দুই সপ্তাহের তুলনায় ঘুমের রাতগুলো কেমন হলো।",
                ),
            )
            IDEAS.forEachIndexed { i, (habit, _) ->
                FilterChip(selected = idea == i, onClick = { idea = i }, label = { Text(ideaName(habit)) })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = length == 7, onClick = { length = 7 }, label = { Text(tr("7 days", "৭ দিন")) })
                FilterChip(selected = length == 14, onClick = { length = 14 }, label = { Text(tr("14 days", "১৪ দিন")) })
                Spacer(Modifier.weight(1f))
                Button(onClick = {
                    val (habit, wanted) = IDEAS[idea]
                    viewModel.setExperiment(Experiment(habit, wanted, LocalDate.now(), length))
                }) { Text(tr("Start", "শুরু")) }
            }
        } else {
            val result = Experiments.evaluate(current, notes.journal, days, LocalDate.now())
            Text(ideaName(current.habit), Modifier.padding(top = 8.dp), fontFamily = HeadingFont, fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
            Muted(
                if (result.finished) tr("Finished", "শেষ হয়েছে")
                else tr("Day ${result.day} of ${current.days}", "${current.days} দিনের ${result.day} নম্বর দিন"),
            )
            GrowBar((result.day.toFloat() / current.days).coerceAtMost(1f), Palette.Brand)
            Muted(tr("Kept on ${result.kept} days, not on ${result.missed}.", "রাখতে পেরেছেন ${result.kept} দিন, পারেননি ${result.missed} দিন।"))
            result.metrics.forEach {
                val name = when (it.metric) {
                    Metric.HRV -> "HRV"
                    Metric.SLEEP_HR -> tr("Sleeping heart rate", "ঘুমের হার্ট রেট")
                    Metric.ASLEEP -> tr("Sleep", "ঘুম")
                }
                val measure = when (it.metric) {
                    Metric.HRV -> Measure.HRV
                    Metric.SLEEP_HR -> Measure.SLEEP_HR
                    Metric.ASLEEP -> Measure.ASLEEP
                }
                val before = it.before
                val during = it.during
                Line(
                    name,
                    if (before != null && during != null) "${measureValue(measure, before)} → ${measureValue(measure, during)}" else "—",
                    if (before == null || during == null) {
                        tr(
                            "nights: ${it.beforeNights} before, ${it.duringNights} during; ${Experiments.MIN_NIGHTS} of each needed",
                            "রাত: আগে ${it.beforeNights}, চলাকালে ${it.duringNights}; দুটোতেই ${Experiments.MIN_NIGHTS} লাগবে",
                        )
                    } else null,
                )
            }
            Muted(
                tr(
                    "Tick the journal above every day, \"None of these\" included. A few days can differ by chance.",
                    "ওপরের জার্নাল প্রতিদিন পূরণ করুন, \"কোনোটাই না\" হলেও। কয়েক দিনের পার্থক্য কাকতালীয়ও হতে পারে।",
                ),
            )
            OutlinedButton(onClick = { viewModel.setExperiment(null) }) {
                Text(if (result.finished) tr("Try another", "আরেকটা করুন") else tr("Stop", "বন্ধ করুন"))
            }
        }
    }
}
