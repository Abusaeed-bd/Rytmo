package com.abusaeed.rytmo.ui

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.abusaeed.rytmo.background.Background
import com.abusaeed.rytmo.background.Notices
import com.abusaeed.rytmo.data.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abusaeed.rytmo.domain.DaySummary
import com.abusaeed.rytmo.domain.Sample
import com.abusaeed.rytmo.domain.SleepAnalysis
import com.abusaeed.rytmo.domain.SleepPlan
import com.abusaeed.rytmo.domain.Sources
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
fun SleepScreen(state: HomeState, profile: Profile, saveProfile: (Profile) -> Unit) {
    val date = LocalDate.now()
    val zone = ZoneId.systemDefault()
    val day = state.days.on(date)
    val history = state.days.filter { it.date.isBefore(date) && !it.date.isBefore(date.minusDays(28)) }

    val asleep = day?.asleepMin
    if (day == null || asleep == null) {
        Rise(0) {
            TintCard(Palette.Sleep) {
                Text(tr("No sleep recorded for last night. Open Kstyle to sync the band.", "গত রাতের ঘুমের ডেটা নেই। ব্যান্ড sync করতে Kstyle খুলুন।"))
            }
        }
    } else {
        val score = SleepAnalysis.score(day, profile.sleepNeedMin)!!
        Rise(0) { MoonCircle(asleep, profile.sleepNeedMin) }

        val stages = Sources.preferredSleep(state.today?.sleep.orEmpty()).flatMap { it.stages }
        Rise(1) {
            Panel {
                Text(tr("Last night", "গত রাত"), fontFamily = HeadingFont, fontWeight = FontWeight.SemiBold, fontSize = 23.sp)
                val bed = day.bedTime
                val wake = day.wakeTime
                val times = if (bed != null && wake != null) "${clock(bed)} – ${clock(wake)} · " else ""
                Text(times + tr("Score ${score.score} (draft)", "স্কোর ${score.score} (খসড়া)"), color = Palette.Brand, fontSize = 13.sp)
                if (stages.isNotEmpty()) Hypnogram(stages, tr("Sleep stages", "ঘুমের ধাপ"))
                Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Column4(Glyph.PULSE, tr("Deep", "গভীর"), day.deepMin, Modifier.weight(1f))
                    Column4(Glyph.SPARK, "REM", day.remMin, Modifier.weight(1f))
                    Column4(Glyph.MOON, tr("Light", "হালকা"), day.lightMin, Modifier.weight(1f))
                    Column4(Glyph.SUN, tr("Awake", "জেগে"), day.awakeMin, Modifier.weight(1f))
                }
                BedtimeBar(profile.wakeAt - tonightPlan(state, profile).total)
            }
        }

        Rise(2) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Stage("Deep", Palette.Deep, day.deepMin, history.mapNotNull { it.deepMin }, Modifier.weight(1f))
                    Stage("REM", Palette.Rem, day.remMin, history.mapNotNull { it.remMin }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Stage("Light", Palette.Sleep, day.lightMin, history.mapNotNull { it.lightMin }, Modifier.weight(1f))
                    Stage(tr("Awake", "জেগে"), Palette.Awake, day.awakeMin, history.mapNotNull { it.awakeMin }, Modifier.weight(1f))
                }
            }
        }

        Rise(3) {
            TintCard {
                CardHead(tr("What made the score", "স্কোরের অংশ"), Glyph.SPARK, Palette.Sleep, Motion.BREATHE)
                ScorePart(tr("Hours against need", "দরকারের তুলনায় সময়"), score.duration, Palette.Sleep)
                score.restorative?.let { ScorePart("Deep + REM", it, Palette.Rem) }
                ScorePart(tr("Unbroken sleep", "না ভাঙা ঘুম"), score.continuity, Palette.Oxygen)
                val regular = SleepAnalysis.consistency(date, state.days, zone)
                if (regular != null) {
                    ScorePart(tr("Regular timing (last 7 days)", "নিয়মিততা (গত ৭ দিন)"), regular, Palette.Brand)
                } else {
                    Muted(tr("Regularity appears after 4 nights in a week.", "সপ্তাহে ৪ রাত হলে নিয়মিততা দেখাবে।"))
                }
                SleepAnalysis.debt(date, state.days, profile.sleepNeedMin)?.let { (minutes, nights) ->
                    Row(
                        Modifier
                            .padding(top = 10.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Palette.Warn.copy(alpha = 0.14f))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("Sleep owed", "ঘুমের ঘাটতি"), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Muted(tr("over $nights recorded nights this week", "এই সপ্তাহের $nights রাতে"))
                        }
                        Text(hm(minutes), color = Palette.Warn, fontFamily = NumberFont, fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
                    }
                }
            }
        }

        val from = day.bedTime
        val to = day.wakeTime
        if (from != null && to != null) {
            Rise(4) {
                TintCard {
                    CardHead(tr("While you slept", "ঘুমের সময়"), Glyph.HEART, Palette.Heart, Motion.BEAT, period = 1000)
                    fun during(samples: List<Sample>) = Sources.preferred(samples)
                        .filter { !it.time.isBefore(from) && !it.time.isAfter(to) }
                        .map { it.time to it.value }
                    val heartName = tr("Heart rate", "হার্ট রেট")
                    val heart = during(state.recent.heartRate)
                    Muted("$heartName (bpm)")
                    if (heart.isEmpty()) Muted(tr("No readings", "রিডিং নেই"))
                    else TimeChart(heart, from, to, listOf(50, 70, 90), Palette.Heart, heartName)
                    val hrv = during(state.recent.hrv)
                    Muted("HRV (ms)")
                    if (hrv.isEmpty()) Muted(tr("No readings", "রিডিং নেই"))
                    else TimeChart(hrv, from, to, listOf(20, 60, 100), Palette.Hrv, "HRV")
                }
            }
        }
    }

    Rise(5) { Tonight(profile, tonightPlan(state, profile), saveProfile) }
}

/** One stage tonight against your own usual range. */
@Composable
private fun Stage(name: String, color: Color, value: Int?, history: List<Int>, modifier: Modifier) {
    val usual = SleepAnalysis.typical(history)
    TintCard(color, modifier) {
        Text(name, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(value?.let { hm(it) } ?: "—", fontFamily = NumberFont, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, maxLines = 1)
        Canvas(Modifier.fillMaxWidth().height(14.dp)) {
            val y = size.height / 2
            val edge = 5.dp.toPx()
            drawLine(Palette.Line, Offset(edge, y), Offset(size.width - edge, y), 5.dp.toPx(), StrokeCap.Round)
            if (value != null && usual != null) {
                val top = maxOf(usual.high, value.toDouble(), 1.0) * 1.15
                fun x(v: Double) = edge + (v / top).toFloat() * (size.width - edge * 2)
                drawLine(color.copy(alpha = 0.40f), Offset(x(usual.low), y), Offset(x(usual.high), y), 5.dp.toPx(), StrokeCap.Round)
                drawCircle(color, edge, Offset(x(value.toDouble()), y))
            }
        }
        Muted(
            usual?.let { tr("usual ${hm(it.low.roundToInt())} – ${hm(it.high.roundToInt())}", "সাধারণত ${hm(it.low.roundToInt())} – ${hm(it.high.roundToInt())}") }
                ?: tr("usual range needs 5 nights", "স্বাভাবিক সীমার জন্য ৫ রাত লাগবে"),
        )
    }
}

/** The night's length inside a large pane, under a moon. */
@Composable
private fun MoonCircle(asleep: Int, need: Int) {
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier.size(250.dp).glass(CircleShape, strong = true),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            GlyphIcon(Glyph.MOON, Palette.Brand, 76.dp, filled = true)
            Text(hm(asleep), Modifier.padding(top = 6.dp), fontFamily = NumberFont, fontSize = 42.sp, maxLines = 1)
            Text(tr("of ${hm(need)} needed", "দরকার ${hm(need)}"), color = Palette.Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun Column4(glyph: String, name: String, minutes: Int?, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        GlyphIcon(glyph, Palette.Brand, 20.dp)
        Text(name, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(minutes?.let { hm(it) } ?: "—", color = Palette.Muted, fontSize = 11.5.sp, maxLines = 1)
    }
}

/** When to be in bed tonight, and a button that switches the reminder on. */
@Composable
private fun BedtimeBar(bedMinute: Int) {
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    var on by remember { mutableStateOf(settings.bedNotice) }
    fun switchOn() {
        settings.bedNotice = true
        on = true
        Background.schedule(context)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) switchOn()
    }
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(tr("Tonight, in bed by", "আজ রাতে বিছানায়"), color = Palette.Muted, fontSize = 11.5.sp)
            Text(clock(bedMinute), fontFamily = NumberFont, fontSize = 24.sp)
        }
        if (on) {
            Pill(tr("Reminder on ✓", "মনে করানো চালু ✓"), Palette.Brand)
        } else {
            SageButton(tr("Remind me", "মনে করিয়ে দিন"), {
                if (!Notices.allowed(context) && Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                else switchOn()
            })
        }
    }
}

@Composable
private fun ScorePart(label: String, percent: Int, color: Color) {
    Column(Modifier.padding(top = 10.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(label, Modifier.weight(1f), fontSize = 13.sp)
            Text("$percent%", color = color, fontFamily = NumberFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
        GrowBar(percent / 100f, color)
    }
}

@Composable
private fun Tonight(profile: Profile, plan: SleepPlan, saveProfile: (Profile) -> Unit) {
    val context = LocalContext.current
    val bed = profile.wakeAt - plan.total
    TintCard(Palette.Sleep) {
        CardHead(tr("Tonight", "আজ রাতে"), Glyph.CLOCK, Palette.Sleep, filled = false)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
            Step(Glyph.CUP, Palette.Warn, clock(bed - 45), tr("Wind down", "প্রস্তুতি"), Modifier.weight(1f))
            Step(Glyph.MOON, Palette.Sleep, clock(bed), tr("In bed", "বিছানায়"), Modifier.weight(1f))
            Step(Glyph.CLOCK, Palette.Brand, clock(profile.wakeAt), tr("Wake up ✎", "উঠবেন ✎"), Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable {
                TimePickerDialog(
                    context,
                    { _, hour, minute -> saveProfile(profile.copy(wakeAt = hour * 60 + minute)) },
                    profile.wakeAt / 60,
                    profile.wakeAt % 60,
                    false,
                ).show()
            })
        }
        SleepParts(plan)
        Muted(tr("For ${hm(plan.total)} of sleep. Tap the wake time to change it.", "${hm(plan.total)} ঘুমের জন্য। ওঠার সময় বদলাতে তাতে চাপুন।"))
    }
}

@Composable
private fun Step(glyph: String, color: Color, time: String, label: String, modifier: Modifier) {
    Column(modifier.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            GlyphIcon(glyph, color, 20.dp)
        }
        Text(time, Modifier.padding(top = 6.dp), fontFamily = NumberFont, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1)
        Text(label, color = Palette.Muted, fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}
