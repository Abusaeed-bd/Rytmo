package com.abusaeed.rytmo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abusaeed.rytmo.domain.BmiBand
import com.abusaeed.rytmo.domain.Body
import com.abusaeed.rytmo.domain.HeightUnit
import com.abusaeed.rytmo.domain.Sex
import com.abusaeed.rytmo.domain.Units
import com.abusaeed.rytmo.domain.WaistBand
import com.abusaeed.rytmo.domain.Weighing
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class Measuring { NONE, WEIGHT, WAIST, GOAL }

private const val WAIST = "waist"
private const val CM_PER_INCH = 2.54
private val DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

/** Weight, BMI, waist and a goal, from what the person types in now and then. */
@Composable
fun MeasuresCard(profile: Profile, notes: Notes, viewModel: HomeViewModel) {
    val prefs = LocalPrefs.current
    var asking by rememberSaveable { mutableStateOf(Measuring.NONE) }
    val zone = ZoneId.systemDefault()
    val history = Body.history(
        notes.logs.filter { it.type == "weight" }.sortedBy { it.time }
            .map { Instant.ofEpochMilli(it.time).atZone(zone).toLocalDate() to it.value },
    )
    val latest = history.lastOrNull()
    val waist = notes.logs.filter { it.type == WAIST }.maxByOrNull { it.time }
    val height = profile.heightCm
    val adult = profile.age >= Body.ADULT
    val inches = prefs.heightUnit == HeightUnit.FEET
    val unit = prefs.weightUnit
    val plainUnit = if (unit == com.abusaeed.rytmo.domain.WeightUnit.KG) "kg" else "lb"

    TintCard(Palette.Brand) {
        CardHead(tr("Body measures", "শরীরের মাপ"), Glyph.BODY, Palette.Brand) {
            latest?.let { BigValue(decimal(Units.weight(it.kg, unit)), plainUnit, size = 24) }
        }

        if (latest == null) {
            Muted(tr("Note your weight now and then to see where it is heading.", "মাঝে মাঝে ওজন লিখলে কোন দিকে যাচ্ছে দেখা যাবে।"))
        } else {
            Muted(tr("Last written ${DAY.format(latest.date)}", "শেষ লেখা ${DAY.format(latest.date)}"))
            if (history.size >= 2) {
                WeightChart(history.filter { ChronoUnit.DAYS.between(it.date, latest.date) <= 180 })
                val change = Body.monthChange(history)
                Muted(
                    tr("Line: smoothed weight, now ${weightText(latest.trend, unit)}", "রেখা: গড় করা ওজন, এখন ${weightText(latest.trend, unit)}") +
                        (change?.let {
                            val sign = if (it > 0) "+" else if (it < 0) "−" else ""
                            tr(" · about a month: $sign${weightText(abs(it), unit)}", " · প্রায় এক মাসে $sign${weightText(abs(it), unit)}")
                        } ?: ""),
                )
            }
        }
        OutlinedButton(onClick = { asking = Measuring.WEIGHT }, Modifier.padding(top = 4.dp)) { Text(tr("Add weight", "ওজন লিখুন")) }

        if (latest != null) {
            val bmi = Body.bmi(latest.kg, height)
            when {
                bmi == null -> Muted(tr("Add your height in your profile to see BMI.", "BMI দেখতে প্রোফাইলে উচ্চতা দিন।"))
                profile.age == 0 -> Muted(tr("Add your date of birth: BMI is read differently for children.", "জন্ম তারিখ দিন: ছোটদের BMI আলাদাভাবে ধরা হয়।"))
                !adult -> Muted(tr("The adult BMI ranges do not apply under 18.", "১৮-এর কম বয়সে বড়দের BMI-এর ভাগ খাটে না।"))
                else -> {
                    val (word, color) = when (Body.band(bmi)) {
                        BmiBand.UNDER -> tr("Under weight", "ওজন কম") to Palette.Warn
                        BmiBand.LOWER_RISK -> tr("Lower risk", "কম ঝুঁকি") to Palette.Good
                        BmiBand.RAISED_RISK -> tr("Raised risk", "ঝুঁকি বাড়তি") to Palette.Warn
                        BmiBand.HIGH_RISK -> tr("High risk", "ঝুঁকি বেশি") to Palette.Bad
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("BMI ${decimal(bmi)}", Modifier.weight(1f), fontFamily = NumberFont, fontSize = 18.sp)
                        Pill(word, color)
                    }
                    Body.healthyRange(height)?.let {
                        Muted(
                            tr(
                                "For your height: ${weightText(it.low, unit)} – ${weightText(it.high, unit)} (BMI 18.5–22.9).",
                                "আপনার উচ্চতায়: ${weightText(it.low, unit)} – ${weightText(it.high, unit)} (BMI ১৮.৫–২২.৯)।",
                            ),
                        )
                    }
                    Muted(
                        tr(
                            "Ranges for Asian adults; 23 and up is raised risk, 27.5 and up high. BMI is not a diagnosis and can mislead with much muscle or in pregnancy.",
                            "এশীয় প্রাপ্তবয়স্কদের হিসাব: ২৩ থেকে ঝুঁকি বাড়তি, ২৭.৫ থেকে বেশি। BMI রোগ নির্ণয় নয়; পেশি বেশি হলে বা গর্ভাবস্থায় ঠিক ছবি দেয় না।",
                        ),
                    )
                }
            }
        }

        if (adult) {
            val ratio = waist?.let { Body.waistRatio(it.value, height) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Line(
                        tr("Waist", "কোমর"),
                        waist?.let { if (inches) "${decimal(it.value / CM_PER_INCH)} in" else "${it.value.roundToInt()} cm" } ?: "—",
                        sub = ratio?.let {
                            when (Body.waistBand(it)) {
                                WaistBand.BELOW_HALF -> tr("Under half your height", "উচ্চতার অর্ধেকের কম")
                                WaistBand.HALF_OR_MORE -> tr("Half your height or more: raised risk", "উচ্চতার অর্ধেক বা বেশি: ঝুঁকি বাড়তি")
                                WaistBand.HIGH -> tr("0.6 of your height or more: higher risk still", "উচ্চতার ৬০% বা বেশি: ঝুঁকি আরও বেশি")
                            }
                        } ?: tr("Best kept under half your height", "উচ্চতার অর্ধেকের কম রাখা ভালো"),
                    )
                }
                TextButton(onClick = { asking = Measuring.WAIST }) { Text(tr("Measure", "মাপুন")) }
            }

            if (height > 0) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        val goal = profile.goalKg.toDouble()
                        Line(
                            tr("Goal weight", "লক্ষ্য ওজন"),
                            if (goal > 0) weightText(goal, unit) else "—",
                            sub = if (goal > 0 && latest != null) {
                                val gap = latest.trend - goal
                                when {
                                    abs(gap) < 0.5 -> tr("You are at your goal", "লক্ষ্যে আছেন")
                                    gap > 0 -> tr("${weightText(gap, unit)} above it", "লক্ষ্যের ${weightText(gap, unit)} উপরে")
                                    else -> tr("${weightText(-gap, unit)} below it", "লক্ষ্যের ${weightText(-gap, unit)} নিচে")
                                }
                            } else {
                                tr("If you want one", "চাইলে দিন")
                            },
                        )
                    }
                    TextButton(onClick = { asking = Measuring.GOAL }) { Text(tr("Set", "দিন")) }
                }
            }

            val resting = profile.sex?.let { sex -> latest?.let { Body.restingKcal(it.kg, height, profile.age, sex) } }
            resting?.let {
                Line(tr("Used at complete rest, a day", "পুরো বিশ্রামে দিনে খরচ"), "≈ ${energyText(it.toDouble(), prefs.energyUnit)}", sub = tr("An estimate", "আনুমানিক"))
            }
            Muted(tr("Sex, only for the resting energy estimate (optional)", "লিঙ্গ, শুধু বিশ্রামের ক্যালরি আন্দাজের জন্য (ইচ্ছা হলে)"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Sex.MALE to tr("Male", "পুরুষ"), Sex.FEMALE to tr("Female", "নারী")).forEach { (sex, name) ->
                    FilterChip(
                        selected = profile.sex == sex,
                        onClick = { viewModel.saveProfile(profile.copy(sex = if (profile.sex == sex) null else sex)) },
                        label = { Text(name) },
                    )
                }
            }
        }
    }

    val close = { asking = Measuring.NONE }
    when (asking) {
        Measuring.NONE -> Unit
        Measuring.WEIGHT -> FieldsDialog(
            tr("Weight", "ওজন"),
            listOf(Field(plainUnit, "")),
            read = { it[0].replace(',', '.').trim().toDoubleOrNull()?.let { v -> Units.kilograms(v, unit) }?.takeIf { kg -> kg in 20.0..300.0 } },
            save = { viewModel.addLog("weight", it) },
            dismiss = close,
            note = tr("About the same time of day each time compares best.", "প্রতিবার দিনের একই সময়ে মাপলে তুলনা ভালো হয়।"),
        )
        Measuring.WAIST -> FieldsDialog(
            tr("Waist", "কোমর"),
            listOf(Field(if (inches) tr("Inches", "ইঞ্চি") else "cm", "")),
            read = { it[0].replace(',', '.').trim().toDoubleOrNull()?.let { v -> if (inches) v * CM_PER_INCH else v }?.takeIf { cm -> cm in 40.0..200.0 } },
            save = { viewModel.addLog(WAIST, it) },
            dismiss = close,
            note = tr(
                "Midway between the lowest rib and the top of the hip bone, after breathing out.",
                "সবচেয়ে নিচের পাঁজর আর কোমরের হাড়ের উপরের মাঝখানে, শ্বাস ছেড়ে।",
            ),
        )
        Measuring.GOAL -> FieldsDialog(
            tr("Goal weight", "লক্ষ্য ওজন"),
            listOf(Field(plainUnit, "")),
            read = {
                val text = it[0].trim()
                if (text.isEmpty()) 0.0
                else text.replace(',', '.').toDoubleOrNull()?.let { v -> Units.kilograms(v, unit) }?.takeIf { kg -> Body.goalAllowed(kg, height) }
            },
            save = { viewModel.saveProfile(profile.copy(goalKg = it.toFloat())) },
            dismiss = close,
            note = Body.healthyRange(height)?.let {
                tr(
                    "Not below ${weightText(it.low, unit)}, the lowest healthy weight for your height. Leave empty to remove.",
                    "আপনার উচ্চতায় সুস্থ ওজনের নিচের সীমা ${weightText(it.low, unit)}-এর কম নেওয়া হবে না। খালি রাখলে লক্ষ্য মুছে যাবে।",
                )
            },
        )
    }
}

/** Each weighing as a dot, with the smoothed line through them, placed by date. */
@Composable
private fun WeightChart(points: List<Weighing>) {
    if (points.size < 2) return
    val unit = LocalPrefs.current.weightUnit
    val low = points.minOf { minOf(it.kg, it.trend) } - 0.5
    val high = points.maxOf { maxOf(it.kg, it.trend) } + 0.5
    val first = points.first().date
    val span = ChronoUnit.DAYS.between(first, points.last().date).coerceAtLeast(1)
    val dot = Palette.Muted
    val line = Palette.Brand
    val grid = Palette.Line
    val described = tr("Weight over time", "সময়ের সাথে ওজন")
    Muted(weightText(high, unit), Modifier.padding(top = 8.dp))
    Canvas(Modifier.fillMaxWidth().height(110.dp).semantics { contentDescription = described }) {
        val pad = 4.dp.toPx()
        fun place(point: Weighing, value: Double) = Offset(
            pad + (size.width - 2 * pad) * ChronoUnit.DAYS.between(first, point.date) / span,
            (pad + (size.height - 2 * pad) * (high - value) / (high - low)).toFloat(),
        )
        drawLine(grid, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
        drawLine(grid, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        val path = Path()
        points.forEachIndexed { i, p ->
            val at = place(p, p.trend)
            if (i == 0) path.moveTo(at.x, at.y) else path.lineTo(at.x, at.y)
            drawCircle(dot, 3.dp.toPx(), place(p, p.kg))
        }
        drawPath(path, line, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
    }
    Row(Modifier.fillMaxWidth()) {
        Muted(DAY.format(first) + " · " + weightText(low, unit), Modifier.weight(1f))
        Muted(DAY.format(points.last().date))
    }
}
