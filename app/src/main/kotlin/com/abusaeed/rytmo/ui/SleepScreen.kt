package com.abusaeed.rytmo.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.abusaeed.rytmo.domain.DaySummary
import com.abusaeed.rytmo.domain.Sample
import com.abusaeed.rytmo.domain.SleepAnalysis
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

    Title(tr("Sleep", "ঘুম"), day?.bedTime?.let { "${clock(it)} – ${day.wakeTime?.let { end -> clock(end) }}" })

    val asleep = day?.asleepMin
    if (day == null || asleep == null) {
        Panel { Text(tr("No sleep recorded for last night. Open Kstyle to sync the band.", "গত রাতের ঘুমের ডেটা নেই। ব্যান্ড sync করতে Kstyle খুলুন।")) }
    } else {
        val score = SleepAnalysis.score(day, profile.sleepNeedMin)!!
        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(hm(asleep), Modifier.weight(1f), fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
                Text(score.score.toString(), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Palette.Indigo)
            }
            Muted(tr("Asleep · Sleep score (draft)", "ঘুমের সময় · ঘুমের স্কোর (খসড়া)"))
            val stages = Sources.preferredSleep(state.today?.sleep.orEmpty()).flatMap { it.stages }
            if (stages.isNotEmpty()) Hypnogram(stages, tr("Sleep stages", "ঘুমের ধাপ"))
        }

        Panel {
            Heading(tr("Stages against your usual", "ধাপ, আপনার স্বাভাবিকের সাথে"))
            Stage("Deep", day, history) { it.deepMin }
            Stage("REM", day, history) { it.remMin }
            Stage("Light", day, history) { it.lightMin }
            Stage(tr("Awake", "জেগে"), day, history) { it.awakeMin }
        }

        Panel {
            Heading(tr("What made the score", "স্কোরের অংশ"))
            Part(tr("Hours against need", "দরকারের তুলনায় সময়"), "${score.duration}%", score.duration)
            score.restorative?.let { Part("Deep + REM", "$it%", it) }
            Part(tr("Unbroken sleep", "না ভাঙা ঘুম"), "${score.continuity}%", score.continuity)
            val regular = SleepAnalysis.consistency(date, state.days, zone)
            if (regular != null) {
                Part(tr("Regular timing (last 7 days)", "নিয়মিততা (গত ৭ দিন)"), "$regular%", regular)
            } else {
                Muted(tr("Regularity appears after 4 nights in a week.", "সপ্তাহে ৪ রাত হলে নিয়মিততা দেখাবে।"))
            }
            SleepAnalysis.debt(date, state.days, profile.sleepNeedMin)?.let { (minutes, nights) ->
                Line(tr("Sleep owed", "ঘুমের ঘাটতি"), hm(minutes), tr("over $nights recorded nights this week", "এই সপ্তাহের $nights রাতে"), Palette.Amber)
            }
        }

        val from = day.bedTime
        val to = day.wakeTime
        if (from != null && to != null) {
            Panel {
                Heading(tr("While you slept", "ঘুমের সময়"))
                fun during(samples: List<Sample>) = Sources.preferred(samples)
                    .filter { !it.time.isBefore(from) && !it.time.isAfter(to) }
                    .map { it.time to it.value }
                val heartName = tr("Heart rate", "হার্ট রেট")
                Muted(heartName)
                TimeChart(during(state.recent.heartRate), from, to, listOf(50, 70, 90), Palette.Coral, heartName)
                Muted("HRV (ms)")
                TimeChart(during(state.recent.hrv), from, to, listOf(20, 60, 100), Palette.Mint, "HRV")
            }
        }
    }

    Tonight(profile, SleepAnalysis.catchUp(LocalDate.now(), state.days, profile.sleepNeedMin), saveProfile)
}

@Composable
private fun Stage(name: String, day: DaySummary, history: List<DaySummary>, pick: (DaySummary) -> Int?) {
    val value = pick(day) ?: return
    val usual = SleepAnalysis.typical(history.mapNotNull(pick))
    Line(
        name,
        hm(value),
        usual?.let { tr("usual ${hm(it.low.roundToInt())} to ${hm(it.high.roundToInt())}", "সাধারণত ${hm(it.low.roundToInt())} থেকে ${hm(it.high.roundToInt())}") }
            ?: tr("usual range needs 5 nights", "স্বাভাবিক সীমার জন্য ৫ রাত লাগবে"),
    )
}

@Composable
private fun Tonight(profile: Profile, catchUp: Int, saveProfile: (Profile) -> Unit) {
    val context = LocalContext.current
    Panel {
        Heading(tr("Tonight", "আজ রাতে"))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Wake up at", "ঘুম থেকে উঠবেন"), Modifier.weight(1f))
            OutlinedButton(onClick = {
                TimePickerDialog(
                    context,
                    { _, hour, minute -> saveProfile(profile.copy(wakeAt = hour * 60 + minute)) },
                    profile.wakeAt / 60,
                    profile.wakeAt % 60,
                    false,
                ).show()
            }) { Text(clock(profile.wakeAt)) }
        }
        val bed = profile.wakeAt - profile.sleepNeedMin - catchUp
        Line(tr("Wind down", "প্রস্তুতি শুরু"), clock(bed - 45))
        Line(
            tr("Be in bed by", "বিছানায় যান"),
            clock(bed),
            if (catchUp == 0) {
                tr("for ${hm(profile.sleepNeedMin)} of sleep", "${hm(profile.sleepNeedMin)} ঘুমের জন্য")
            } else {
                tr("${hm(profile.sleepNeedMin)} of sleep + $catchUp min to catch up", "${hm(profile.sleepNeedMin)} ঘুম + ঘাটতি পোষাতে $catchUp মিনিট")
            },
            Palette.Indigo,
        )
    }
}
