package com.abusaeed.rytmo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abusaeed.rytmo.domain.Confidence
import com.abusaeed.rytmo.domain.Feel
import com.abusaeed.rytmo.domain.Formula
import com.abusaeed.rytmo.domain.Input
import com.abusaeed.rytmo.domain.Recovery
import com.abusaeed.rytmo.domain.Sources
import com.abusaeed.rytmo.domain.Trend
import com.abusaeed.rytmo.domain.Why
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

/** The person's own rating for each day, the latest entry counting. */
fun Notes.feelings(): Map<LocalDate, Int> = logs.filter { it.type == Feel.TYPE }.sortedBy { it.time }.associate {
    java.time.Instant.ofEpochMilli(it.time).atZone(ZoneId.systemDefault()).toLocalDate() to it.value.toInt()
}

@Composable
private fun feelWord(rating: Int): String = when (rating) {
    1 -> tr("Very tired", "খুব ক্লান্ত")
    2 -> tr("Tired", "ক্লান্ত")
    3 -> tr("Okay", "ঠিকঠাক")
    4 -> tr("Good", "ভালো")
    else -> tr("Great", "চমৎকার")
}

/** One tap on how the day feels, and whether the scores have been agreeing with those taps. */
@Composable
fun FeelCard(state: HomeState, profile: Profile, notes: Notes, viewModel: HomeViewModel) {
    val today = LocalDate.now()
    val ratings = notes.feelings()
    val said = ratings[today]
    var changing by rememberSaveable { mutableStateOf(false) }
    val colors = listOf(Palette.Bad, Palette.Warn, Palette.Sleep, Palette.Brand, Palette.Good)

    Panel {
        if (said != null && !changing) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    tr("Today you feel: ", "আজ লাগছে: ") + feelWord(said),
                    Modifier.weight(1f), fontWeight = FontWeight.SemiBold,
                )
                TextButton(onClick = { changing = true }) { Text(tr("Change", "বদলান")) }
            }
        } else {
            Heading(tr("How do you feel?", "আজ কেমন লাগছে?"))
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                (1..5).forEach { rating ->
                    Column(
                        Modifier.weight(1f).selectable(selected = said == rating, role = Role.RadioButton) {
                            viewModel.setFeel(rating)
                            changing = false
                        },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val color = colors[rating - 1]
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(color.copy(alpha = if (said == rating) 0.55f else 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) { Text("$rating", fontFamily = NumberFont, fontWeight = FontWeight.SemiBold, fontSize = 17.sp) }
                        Text(feelWord(rating), fontSize = 10.5.sp, color = Palette.Muted, textAlign = TextAlign.Center, lineHeight = 13.sp)
                    }
                }
            }
        }
        val agreement = Feel.agreement(ratings, state.days, profile.sleepNeedMin)
        val good = agreement.goodRecovery
        val low = agreement.lowRecovery
        Muted(
            when (agreement.verdict) {
                null -> tr(
                    "${agreement.days} of ${Feel.REQUIRED_DAYS} days to compare your answers with Recovery. Your answer does not change the score.",
                    "আপনার উত্তর আর Recovery মেলাতে ${Feel.REQUIRED_DAYS} দিনের মধ্যে ${agreement.days} দিন হয়েছে। আপনার উত্তর স্কোর বদলায় না।",
                )
                Feel.Verdict.NEEDS_BOTH -> tr(
                    "To compare, at least 3 good days and 3 tired days are needed.",
                    "তুলনার জন্য অন্তত ৩টা ভালো দিন আর ৩টা ক্লান্ত দিন লাগবে।",
                )
                Feel.Verdict.AGREES -> tr(
                    "Recovery averages $good on your good days and $low on your tired days, so it agrees with you.",
                    "ভালো লাগার দিনে Recovery গড়ে $good, ক্লান্ত দিনে $low। স্কোর আপনার অনুভূতির সাথে মিলছে।",
                )
                Feel.Verdict.SAME -> tr(
                    "Recovery averages $good on good days and $low on tired days: it is not picking up what you feel.",
                    "ভালো দিনে Recovery গড়ে $good, ক্লান্ত দিনে $low। স্কোর আপনার অনুভূতি ধরতে পারছে না।",
                )
                Feel.Verdict.DISAGREES -> tr(
                    "Recovery averages $good on good days and $low on tired days: the opposite of what you feel.",
                    "ভালো দিনে Recovery গড়ে $good, ক্লান্ত দিনে $low। স্কোর আপনার অনুভূতির উল্টো বলছে।",
                )
            },
        )
    }
}

@Composable
fun inputName(input: Input): String = when (input) {
    Input.HRV -> "HRV"
    Input.SLEEP_HR -> tr("sleeping heart rate", "ঘুমের হার্ট রেট")
    Input.SLEEP -> tr("sleep length", "ঘুমের সময়")
}

/** Why today's Recovery is what it is, under the three bars. */
@Composable
fun RecoveryReasons(state: HomeState, profile: Profile, ready: Recovery.Ready) {
    val date = LocalDate.now()
    val why = Why.recovery(date, state.days, profile.sleepNeedMin) ?: return
    val most = why.points.first { it.input == why.biggest }

    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(tr("Why ${ready.score}", "কেন ${ready.score}"), fontWeight = FontWeight.SemiBold)
        why.points.forEach {
            Line(inputName(it.input).replaceFirstChar(Char::uppercase), tr("${it.got} of ${it.most}", "${it.most}-এ ${it.got}"))
        }
        if (most.lost > 0) {
            Text(
                tr(
                    "Most points are lost on ${inputName(why.biggest)}: ${most.lost}.",
                    "সবচেয়ে বেশি কাটা গেছে ${inputName(why.biggest)}-এ: ${most.lost} পয়েন্ট।",
                ),
                fontSize = 13.sp,
            )
        }
        why.withFullSleep?.let {
            Text(
                tr("With your full sleep need it would have been $it.", "দরকার মতো ঘুম হলে স্কোর হতো $it।"),
                fontSize = 13.sp,
            )
        }
        val change = why.sinceYesterday
        val moved = why.movedBy
        if (change != null && change != 0 && moved != null) {
            Text(
                if (change > 0) {
                    tr("$change more than yesterday, mostly from ${inputName(moved)}.", "গতকালের চেয়ে $change বেশি, মূলত ${inputName(moved)}-এর জন্য।")
                } else {
                    tr("${abs(change)} less than yesterday, mostly from ${inputName(moved)}.", "গতকালের চেয়ে ${abs(change)} কম, মূলত ${inputName(moved)}-এর জন্য।")
                },
                fontSize = 13.sp,
            )
        }
        Why.hrvTrend(date, state.days)?.let {
            val word = when (it.trend) {
                Trend.HIGHER -> tr("above", "বেশি")
                Trend.LOWER -> tr("below", "কম")
                Trend.STEADY -> tr("level with", "সমান")
            }
            Text(
                tr(
                    "7-day HRV is ${it.recent} ms, $word your earlier ${it.before} ms.",
                    "৭ দিনের গড় HRV ${it.recent} ms, আগের ${it.before} ms-এর তুলনায় $word।",
                ),
                fontSize = 13.sp,
            )
        }

        val day = state.days.on(date)
        val bed = day?.bedTime
        val wake = day?.wakeTime
        val readings = if (bed != null && wake != null) {
            Sources.preferred(state.recent.hrv.filter { it.time >= bed && it.time <= wake }).size.takeIf { it > 0 }
        } else {
            null
        }
        val nights = minOf(ready.hrvBaseline.count, ready.sleepHrBaseline.count)
        val (label, color) = when (Why.confidence(nights, readings)) {
            Confidence.GOOD -> tr("Good basis", "ভিত্তি ভালো") to Palette.Good
            Confidence.FAIR -> tr("Early days", "ভিত্তি এখনো অল্প") to Palette.Warn
            Confidence.LOW -> tr("Thin data last night", "গত রাতের ডেটা কম") to Palette.Warn
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Pill(label, color)
            Muted(
                tr("$nights usual nights", "$nights রাতের স্বাভাবিক") +
                    (readings?.let { tr(" · $it HRV readings last night", " · গত রাতে $it টা HRV রিডিং") } ?: ""),
            )
        }
        Muted(tr("Formula version ${Formula.VERSION}", "সূত্রের সংস্করণ ${Formula.VERSION}"))
    }
}
