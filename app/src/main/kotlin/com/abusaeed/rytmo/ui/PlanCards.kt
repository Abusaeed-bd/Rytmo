package com.abusaeed.rytmo.ui

import androidx.compose.foundation.layout.Arrangement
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
import com.abusaeed.rytmo.domain.Load
import com.abusaeed.rytmo.domain.LoadTarget
import com.abusaeed.rytmo.domain.Resilience
import com.abusaeed.rytmo.domain.ResilienceResult
import com.abusaeed.rytmo.domain.ResilienceScore
import com.abusaeed.rytmo.domain.SleepPlan
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Tonight's sleep need, the same for every screen. */
fun tonightPlan(state: HomeState, profile: Profile): SleepPlan =
    SleepPlan.forNight(LocalDate.now(), state.days, profile.sleepNeedMin, state.recent.sleep, ZoneId.systemDefault())

/** The parts of tonight's need; nothing to show on a day that changes nothing. */
@Composable
fun SleepParts(plan: SleepPlan) {
    if (plan.total == plan.base && plan.load == 0 && plan.catchUp == 0 && plan.nap == 0) return
    @Composable
    fun part(label: String, value: String, color: Color = Palette.Ink) {
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(label, Modifier.weight(1f), fontSize = 13.sp)
            Text(value, color = color, fontFamily = NumberFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
    }
    part(tr("Usual need", "সাধারণ দরকার"), hm(plan.base))
    if (plan.load > 0) part(tr("Today's load", "আজকের লোড"), "+ ${hm(plan.load)}", Palette.MoveDeep)
    if (plan.catchUp > 0) part(tr("Sleep owed", "ঘুমের ঘাটতি"), "+ ${hm(plan.catchUp)}", Palette.Warn)
    if (plan.nap > 0) part(tr("Nap", "দিনের ঘুম"), "− ${hm(plan.nap)}", Palette.Brand)
    part(tr("Tonight", "আজ রাতে"), hm(plan.total), Palette.Sleep)
}

@Composable
fun LoadGoalCard(state: HomeState, profile: Profile, load: Double?) {
    val today = LocalDate.now()
    val target = LoadTarget.daily(today, state.days, profile.sleepNeedMin)
    TintCard(Palette.MoveDeep) {
        CardHead(tr("Load goal", "লোডের লক্ষ্য"), Glyph.LOAD, Palette.MoveDeep) {
            target?.let { Pill("${decimal(it.low)} – ${decimal(it.high)}", Palette.MoveDeep) }
        }
        if (profile.age == 0) {
            Muted(tr("Add your date of birth to see Load.", "Load দেখতে জন্ম তারিখ দিন।"))
            return@TintCard
        }
        if (target == null) {
            Muted(tr("The goal appears after ${LoadTarget.MIN_DAYS} days with Load.", "${LoadTarget.MIN_DAYS} দিনের Load হলে লক্ষ্য দেখাবে।"))
            return@TintCard
        }
        val now = load ?: 0.0
        Muted(
            when {
                load == null -> tr("No heart rate readings today.", "আজ হার্ট রেটের রিডিং নেই।")
                now < target.low -> tr("Today ${decimal(now)}. Room for more.", "আজ ${decimal(now)}। আরও করা যায়।")
                now <= target.high -> tr("Today ${decimal(now)}. In your goal.", "আজ ${decimal(now)}। লক্ষ্যের মধ্যে আছেন।")
                else -> tr("Today ${decimal(now)}. Above the goal, take it easy.", "আজ ${decimal(now)}। লক্ষ্য ছাড়িয়েছে, এবার একটু হালকা থাকুন।")
            },
        )
        GrowBar((now / target.high).toFloat(), Palette.MoveDeep, 8.dp)

        val from = today.with(TemporalAdjusters.previousOrSame(LocalPrefs.current.weekStart))
        val week = state.days.filter { !it.date.isBefore(from) && !it.date.isAfter(today) }.mapNotNull { it.load }
        val weekly = LoadTarget.weekly(from, state.days)
        if (week.isNotEmpty() && weekly != null) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("This week, a day on average", "এই সপ্তাহ, দিনে গড়ে"), Modifier.weight(1f), fontSize = 13.sp)
                Text(decimal(week.average()), fontFamily = NumberFont, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            }
            Muted(
                tr(
                    "${week.size} ${if (week.size == 1) "day" else "days"} so far · goal ${decimal(weekly.low)} – ${decimal(weekly.high)}",
                    "এ পর্যন্ত ${week.size} দিন · লক্ষ্য ${decimal(weekly.low)} – ${decimal(weekly.high)}",
                ),
            )
        }
        Muted(
            if (target.fromRecovery) {
                tr("From your usual load and today's Recovery. A draft, of ${Load.SCALE.toInt()}.", "আপনার সাধারণ লোড ও আজকের Recovery থেকে। খসড়া, ${Load.SCALE.toInt()}-এর মধ্যে।")
            } else {
                tr("From your usual load. Recovery will be counted once it is ready.", "আপনার সাধারণ লোড থেকে। Recovery তৈরি হলে সেটাও ধরা হবে।")
            },
        )
    }
}

@Composable
fun ResilienceCard(state: HomeState, profile: Profile) {
    val result = ResilienceScore.compute(LocalDate.now(), state.days, profile.sleepNeedMin, ZoneId.systemDefault())
    TintCard(Palette.Brand) {
        CardHead(tr("Resilience", "সহনশক্তি"), Glyph.RESILIENCE, Palette.Brand) {
            if (result is ResilienceResult.Ready) {
                when (result.level) {
                    Resilience.STRONG -> Pill(tr("Strong", "ভালো"), Palette.Good)
                    Resilience.STEADY -> Pill(tr("Steady", "মোটামুটি"), Palette.Brand)
                    Resilience.STRAINED -> Pill(tr("Strained", "চাপে আছে"), Palette.Warn)
                }
            }
        }
        when (result) {
            is ResilienceResult.Learning -> {
                Muted(
                    tr(
                        "Still learning: ${result.nights} of ${result.required} nights. It needs sleep, heart rate and HRV.",
                        "এখনো শিখছে: ${result.required} রাতের মধ্যে ${result.nights}। ঘুম, হার্ট রেট আর HRV লাগবে।",
                    ),
                )
                GrowBar(result.nights / result.required.toFloat(), Palette.Brand, 8.dp)
            }
            is ResilienceResult.Ready -> {
                @Composable
                fun part(label: String, percent: Int) {
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(label, Modifier.weight(1f), fontSize = 13.sp)
                        Text("$percent%", fontFamily = NumberFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                    GrowBar(percent / 100f, Palette.Brand)
                }
                part(tr("Nights within your usual", "স্বাভাবিকের মধ্যে থাকা রাত"), result.signals)
                part(tr("Sleep against need", "দরকারের তুলনায় ঘুম"), result.sleep)
                result.regular?.let { part(tr("Regular timing", "নিয়মিততা"), it) }
                Muted(tr("Over the last 14 nights. A draft, not a medical measure.", "গত ১৪ রাতের হিসাব। খসড়া, চিকিৎসার মাপ নয়।"))
            }
        }
    }
}
