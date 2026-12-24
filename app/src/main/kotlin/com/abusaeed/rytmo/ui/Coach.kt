package com.abusaeed.rytmo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.abusaeed.rytmo.domain.Advice
import com.abusaeed.rytmo.domain.AdviceKind
import com.abusaeed.rytmo.domain.Coach
import com.abusaeed.rytmo.domain.Habits
import com.abusaeed.rytmo.domain.Metric
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoachCards(state: HomeState, profile: Profile, notes: Notes, viewModel: HomeViewModel) {
    val today = LocalDate.now()
    // Once answering starts the question stays until "Done", so several things can be ticked.
    var answering by rememberSaveable { mutableStateOf(false) }
    val question = Coach.question(today, state.days, notes.journal)

    if (question != null || answering) {
        val about = today.minusDays(1)
        Panel {
            Heading(tr("Coach asks", "কোচ জানতে চায়"))
            Text(
                if (question?.because == true) {
                    tr(
                        "Last night looked different from your usual. Did any of these happen yesterday?",
                        "গত রাতটা আপনার স্বাভাবিকের মতো ছিল না। কাল কি এর কোনোটা হয়েছিল?",
                    )
                } else {
                    tr("What did yesterday include?", "কাল কোনগুলো হয়েছিল?")
                },
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (Habits.TAGS + Habits.NONE).forEach { tag ->
                    FilterChip(
                        selected = tag in notes.journal[about].orEmpty(),
                        onClick = {
                            answering = tag != Habits.NONE
                            viewModel.toggleHabit(about, tag)
                        },
                        label = { Text(habitName(tag)) },
                    )
                }
            }
            if (answering) Button(onClick = { answering = false }) { Text(tr("Done", "হয়ে গেছে")) }
        }
    }

    val advice = Coach.advise(today, state.days, profile.sleepNeedMin, notes.journal, notes.ratings)
    if (advice.isEmpty()) return
    Panel {
        Heading(tr("Coach", "কোচ"), tr("On this phone", "ফোনের ভেতরে"))
        advice.forEach { item ->
            Text(adviceText(item, profile))
            val said = notes.ratedToday[item.kind]
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (said == null) {
                    OutlinedButton(onClick = { viewModel.rate(item.kind, true) }) { Text(tr("Useful", "কাজে লাগল")) }
                    TextButton(onClick = { viewModel.rate(item.kind, false) }) { Text(tr("Not useful", "লাগল না")) }
                } else {
                    Muted(if (said) tr("Marked useful", "কাজে লেগেছে বলেছেন") else tr("Marked not useful", "কাজে লাগেনি বলেছেন"))
                }
            }
        }
        Muted(tr("General guidance from your own numbers, not medical advice.", "আপনার নিজের সংখ্যা থেকে সাধারণ পরামর্শ, চিকিৎসা পরামর্শ নয়।"))
    }
}

@Composable
private fun adviceText(advice: Advice, profile: Profile): String = when (advice.kind) {
    AdviceKind.KEEPS_OFF -> tr(
        "Your night signals have been outside your usual for 3 days. Rest, and if you feel unwell or it continues, see a doctor.",
        "৩ দিন ধরে রাতের সংকেত আপনার স্বাভাবিকের বাইরে। বিশ্রাম নিন, খারাপ লাগলে বা এমন চলতে থাকলে ডাক্তার দেখান।",
    )
    AdviceKind.SIGNALS_OFF -> tr(
        "Heart rate was up and HRV down last night. This can happen after poor sleep, a late meal, stress or illness. Take it easy.",
        "গত রাতে হার্ট রেট বেশি আর HRV কম ছিল। কম ঘুম, রাতে দেরিতে খাওয়া, চাপ বা অসুস্থতায় এমন হতে পারে। আজ হালকা থাকুন।",
    )
    AdviceKind.REST_DAY -> tr("Recovery is low. Keep today light: walk, drink water, skip hard exercise.", "রিকভারি কম। আজ হালকা থাকুন: হাঁটুন, পানি খান, ভারী ব্যায়াম বাদ দিন।")
    AdviceKind.EASY_DAY -> tr("Recovery is fair. A moderate day suits you.", "রিকভারি মাঝারি। আজ মাঝারি পরিশ্রম ঠিক আছে।")
    AdviceKind.PUSH_DAY -> tr("Recovery is good. A good day for harder exercise if you want it.", "রিকভারি ভালো। চাইলে আজ ভারী ব্যায়াম করতে পারেন।")
    AdviceKind.EARLIER_BED -> {
        val bed = clock(profile.wakeAt - profile.sleepNeedMin - (advice.minutes ?: 0))
        tr(
            "You are short of sleep. Try being in bed by $bed tonight: your usual need plus ${advice.minutes} minutes to catch up.",
            "আপনার ঘুম কম হচ্ছে। আজ $bed-এর মধ্যে বিছানায় যান: আপনার দরকারি ঘুমের সাথে ঘাটতি পোষাতে ${advice.minutes} মিনিট বাড়তি।",
        )
    }
    AdviceKind.HABIT -> {
        val effect = advice.effect!!
        val habit = habitName(effect.tag)
        val what = when (effect.metric) {
            Metric.HRV -> tr("your HRV was lower", "আপনার HRV কম ছিল")
            Metric.SLEEP_HR -> tr("your sleeping heart rate was higher", "আপনার ঘুমের হার্ট রেট বেশি ছিল")
            Metric.ASLEEP -> tr("you slept less", "ঘুম কম হয়েছে")
        }
        tr("After days with “$habit”, $what. Try a week without it and compare.", "“$habit” থাকা দিনের পর $what। এক সপ্তাহ বাদ দিয়ে মিলিয়ে দেখুন।")
    }
    AdviceKind.WEAR_AT_NIGHT -> tr("Wear the band tonight and open Kstyle in the morning, so last night’s data arrives.", "আজ রাতে ব্যান্ড পরে ঘুমান আর সকালে Kstyle খুলুন, তাহলে রাতের ডেটা আসবে।")
}
