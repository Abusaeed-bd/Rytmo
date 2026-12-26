package com.abusaeed.rytmo.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abusaeed.rytmo.domain.LoadTarget
import com.abusaeed.rytmo.domain.Band
import com.abusaeed.rytmo.domain.DataType
import com.abusaeed.rytmo.domain.DayDetail
import com.abusaeed.rytmo.domain.HealthMonitor
import com.abusaeed.rytmo.domain.Input
import com.abusaeed.rytmo.domain.Recovery
import com.abusaeed.rytmo.domain.RecoveryScore
import com.abusaeed.rytmo.domain.SleepAnalysis
import com.abusaeed.rytmo.domain.Sources
import com.abusaeed.rytmo.domain.Vital
import com.abusaeed.rytmo.domain.VitalStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
fun TodayScreen(
    state: HomeState,
    profile: Profile,
    notes: Notes,
    privacy: Privacy,
    viewModel: HomeViewModel,
    open: (Tab) -> Unit,
    openBand: () -> Unit,
) {
    val date = LocalDate.now()
    val zone = ZoneId.systemDefault()
    val day = state.days.on(date)
    val today = state.today
    val recovery = RecoveryScore.compute(date, state.days, profile.sleepNeedMin)
    val sleepScore = day?.let { SleepAnalysis.score(it, profile.sleepNeedMin) }
    val heart = Sources.preferred(today?.readings?.get(DataType.HEART_RATE).orEmpty())
    val exercise = today?.readings?.get(DataType.EXERCISE).orEmpty()

    if (privacy.askAboutBackup) BackupQuestion(viewModel)

    // One clock for the ring, the numbers and the bars. A tap on the ring runs it again.
    var replay by remember { mutableIntStateOf(0) }
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(replay) {
        entrance.snapTo(0f)
        entrance.animateTo(1f, tween(1600, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)))
    }
    val p = entrance.value
    fun up(value: Int) = (value * p).roundToInt()

    val target = LoadTarget.daily(date, state.days, profile.sleepNeedMin)
    val (word, color) = recoveryWord(recovery)
    var why by rememberSaveable { mutableStateOf(false) }
    val asleep = day?.asleepMin

    Rise(0) { WeatherRow(viewModel.weather) }

    Rise(1) {
        HeroCard(
            headline = headline(recovery),
            advice = when {
                asleep == null -> tr(
                    "No sleep data for last night yet. Open Kstyle to sync the band.",
                    "গত রাতের ঘুমের ডেটা এখনো নেই। ব্যান্ড sync করতে Kstyle খুলুন।",
                )
                profile.sleepNeedMin - asleep >= 15 -> tr(
                    "You slept ${hm(profile.sleepNeedMin - asleep)} less than you need.",
                    "দরকারের চেয়ে ${hm(profile.sleepNeedMin - asleep)} কম ঘুমিয়েছেন।",
                )
                else -> tr("You got about the sleep you need.", "দরকার মতো ঘুম হয়েছে।")
            },
            fraction = p * when (recovery) {
                is Recovery.Ready -> recovery.score / 100f
                is Recovery.Calibrating -> recovery.nights / recovery.required.toFloat()
                is Recovery.Missing -> 0f
            },
            centre = when (recovery) {
                is Recovery.Ready -> up(recovery.score).toString()
                is Recovery.Calibrating -> "${recovery.nights}/${recovery.required}"
                is Recovery.Missing -> "—"
            },
            word = word,
            wordColor = color,
            onReplay = { replay++ },
            onWhy = { why = !why },
        )
    }
    if (why) RecoveryExplained(recovery, state, profile)

    if (privacy.backupTooBig) {
        Panel {
            Heading(tr("Backup is not being taken", "Backup হচ্ছে না"))
            Muted(
                tr(
                    "There is now more data than Android’s automatic backup takes. Save a backup file in Settings.",
                    "ডেটা Android-এর স্বয়ংক্রিয় backup-এর সীমা পেরিয়ে গেছে। Settings থেকে backup ফাইল সেভ করুন।",
                ),
            )
        }
    }

    Rise(2) { FeelCard(state, profile, notes, viewModel) }

    Rise(2) {
        Shortcuts(
            listOf(
                Triple(Glyph.SLEEP, tr("Sleep", "ঘুম")) { open(Tab.SLEEP) },
                Triple(Glyph.HEART, tr("Heart", "হার্ট")) { open(Tab.BODY) },
                Triple(Glyph.ACTIVITY, tr("Activity", "চলাফেরা")) { open(Tab.ACTIVITY) },
                Triple(Glyph.JOURNAL, tr("Journal", "জার্নাল")) { open(Tab.INSIGHTS) },
                Triple(Glyph.BAND, tr("Band", "ব্যান্ড"), openBand),
            ),
        )
    }

    val energy = run {
        val wake = day?.wakeTime
        val sleepHr = day?.sleepHr
        val start = when {
            recovery is Recovery.Ready && sleepScore != null -> (recovery.score + sleepScore.score) / 2
            else -> sleepScore?.score
        }
        if (wake == null || sleepHr == null || start == null) null
        else DayDetail.energy(start, sleepHr, wake, heart)
    }
    val latestHeart = heart.maxByOrNull { it.time }
    val latestOxygen = Sources.preferred(today?.readings?.get(DataType.SPO2).orEmpty()).maxByOrNull { it.time }
    val oxygen = latestOxygen?.value ?: day?.spo2
    val none = tr("No reading", "রিডিং নেই")

    Heading(tr("Today", "আজ"))
    CardRow {
        Rise(3, Modifier.weight(1f)) {
            SmallCard(
                tr("Sleep score", "ঘুমের স্কোর"), sleepScore?.let { up(it.score).toString() } ?: "—",
                asleep?.let { hm(it) } ?: none, Modifier.fillMaxWidth(), { open(Tab.SLEEP) },
            ) { NightBars((5L downTo 0L).map { state.days.on(date.minusDays(it))?.asleepMin }, p) }
        }
        Rise(4, Modifier.weight(1f)) {
            val load = day?.load
            SmallCard(
                tr("Load", "লোড"), load?.let { decimal(it * p) } ?: "—",
                when {
                    profile.age == 0 -> tr("Add birth date", "জন্ম তারিখ দিন")
                    target == null -> tr("of 21", "২১-এর মধ্যে")
                    else -> tr("goal ${decimal(target.low)}–${decimal(target.high)}", "লক্ষ্য ${decimal(target.low)}–${decimal(target.high)}")
                },
                Modifier.fillMaxWidth(), { open(Tab.ACTIVITY) },
            ) { HalfArc(load?.let { p * (it / 21.0).toFloat() } ?: 0f) }
        }
        Rise(5, Modifier.weight(1f)) {
            val steps = day?.steps
            val goal = profile.stepGoal
            SmallCard(
                tr("Steps", "পদক্ষেপ"), steps?.let { number((it * p).roundToLong()) } ?: "—",
                when {
                    steps == null -> none
                    steps >= goal -> tr("goal reached", "লক্ষ্য পূরণ")
                    else -> tr("${number(goal - steps)} to go", "আর ${number(goal - steps)}")
                },
                Modifier.fillMaxWidth(), { open(Tab.ACTIVITY) },
            ) { IconChip(Glyph.STEPS, Palette.Brand) }
        }
    }
    CardRow {
        Rise(6, Modifier.weight(1f)) {
            val bpm = latestHeart?.value?.roundToInt()
            val beat = bpm?.let { (60_000 / it.coerceIn(30, 220)) } ?: 1000
            MetricCard(
                tr("Heart rate", "হার্ট রেট"), bpm?.let { up(it).toString() } ?: "—", if (bpm == null) "" else "bpm",
                latestHeart?.let { tr("at ${clock(it.time)}", "${clock(it.time)}-এ") } ?: none,
                Palette.Heart, Modifier.fillMaxWidth(),
                onClick = { open(Tab.BODY) },
                icon = { IconChip(Glyph.HEART, Palette.Heart, moving = bpm != null, tempo = beat) },
                extra = {
                    if (bpm != null) PulseLine(Palette.Heart, Modifier.fillMaxWidth().height(18.dp), 1600)
                    else Spacer(Modifier.height(18.dp))
                },
            )
        }
        Rise(7, Modifier.weight(1f)) {
            val percent = oxygen?.roundToInt()
            MetricCard(
                tr("Blood oxygen", "রক্তে অক্সিজেন"), percent?.let { up(it).toString() } ?: "—", if (percent == null) "" else "%",
                latestOxygen?.let { tr("at ${clock(it.time)}", "${clock(it.time)}-এ") }
                    ?: if (percent != null) tr("last night", "গত রাতে") else none,
                Palette.Oxygen, Modifier.fillMaxWidth(), fraction = percent?.let { p * it / 100f },
                onClick = { open(Tab.BODY) },
                icon = { IconChip(Glyph.SPO2, Palette.Oxygen) },
            )
        }
    }
    Rise(8) {
        val now = energy?.last()?.second
        TintCard {
            CardHead(tr("Energy (draft)", "এনার্জি (খসড়া)"), Glyph.ENERGY, Palette.Energy) {
                BigValue(now?.let { up(it).toString() } ?: "—", size = 24)
            }
            Spacer(Modifier.height(8.dp))
            GrowBar(now?.let { it / 100f } ?: 0f, Palette.Energy)
            Muted(energy?.let { tr("Started the day at ${it.first().second}", "দিন শুরু ${it.first().second}") } ?: none)
        }
    }

    Panel {
        Heading(tr("Your 24 hours", "আপনার ২৪ ঘণ্টা"))
        DayDial(
            hours = DayDetail.hourly(heart, zone),
            sleep = Sources.preferredSleep(today?.sleep.orEmpty()).map { minuteOfDay(it.start) to minuteOfDay(it.end) },
            exercise = Sources.preferred(exercise).map {
                minuteOfDay(it.time) to (minuteOfDay(it.time) + it.value.toInt()) % 1440
            },
            now = minuteOfDay(Instant.now()),
            centre = latestHeart?.value?.roundToInt()?.toString() ?: "—",
            centreLabel = tr("latest bpm", "শেষ bpm"),
            fraction = 0f,
            color = Palette.Heart,
            description = tr("Your day on a 24 hour clock", "২৪ ঘণ্টার ঘড়িতে আপনার দিন"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Legend(Palette.Heart, tr("Heart rate", "হার্ট রেট"))
            Legend(Palette.Sleep, tr("Sleep", "ঘুম"))
            Legend(Palette.Move, tr("Exercise", "ব্যায়াম"))
        }
    }

    CoachCards(state, profile, notes, viewModel)

    Panel {
        Heading(tr("Last night’s body signals", "গত রাতের শরীরের সংকেত"))
        VitalLine("HRV", "ms", HealthMonitor.check(date, state.days, 3.0) { it.hrvMs }) { open(Tab.BODY) }
        VitalLine(tr("Sleeping heart rate", "ঘুমের হার্ট রেট"), "bpm", HealthMonitor.check(date, state.days, 2.0) { it.sleepHr }) {
            open(Tab.BODY)
        }
        VitalLine("SpO₂", "%", HealthMonitor.check(date, state.days, 0.7) { it.spo2 }) { open(Tab.BODY) }
    }

}

/** One plain line about the day, from the recovery band. */
@Composable
private fun headline(recovery: Recovery): String = when (recovery) {
    is Recovery.Ready -> when (recovery.band) {
        Band.GOOD -> tr("Ready for a strong day", "আজ শরীর ভালো অবস্থায়")
        Band.MODERATE -> tr("Take it steady today", "আজ স্বাভাবিক গতিতে চলুন")
        Band.LOW -> tr("Go easy today", "আজ শরীরকে আরাম দিন")
    }
    is Recovery.Calibrating -> tr("Still learning your body", "আপনার শরীর চিনছি")
    is Recovery.Missing -> tr("Waiting for last night", "গত রাতের ডেটার অপেক্ষা")
}

@Composable
fun recoveryWord(recovery: Recovery): Pair<String, Color> = when (recovery) {
    is Recovery.Ready -> when (recovery.band) {
        Band.GOOD -> tr("Good", "ভালো") to Palette.Good
        Band.MODERATE -> tr("Fair", "মাঝারি") to Palette.Warn
        Band.LOW -> tr("Low", "কম") to Palette.Bad
    }
    is Recovery.Calibrating -> tr("Learning you", "শিখছি") to Palette.Warn
    is Recovery.Missing -> tr("No score", "স্কোর নেই") to Palette.Muted
}

@Composable
fun VitalLine(name: String, unit: String, vital: Vital, onClick: () -> Unit) {
    val value = vital.value?.let { "${it.roundToInt()} $unit" } ?: tr("Missing", "নেই")
    val (status, color) = vitalWord(vital)
    Line(name, value, status, color, onClick)
}

@Composable
fun vitalWord(vital: Vital): Pair<String, Color> = when (vital.status) {
    VitalStatus.IN_RANGE -> tr("In your usual range", "আপনার স্বাভাবিক সীমায়") to Palette.Good
    VitalStatus.ABOVE -> tr("Above your usual", "স্বাভাবিকের চেয়ে বেশি") to Palette.Warn
    VitalStatus.BELOW -> tr("Below your usual", "স্বাভাবিকের চেয়ে কম") to Palette.Warn
    VitalStatus.LEARNING -> tr(
        "Learning your range: ${vital.nights}/${HealthMonitor.MIN_NIGHTS} nights",
        "সীমা শিখছি: ${vital.nights}/${HealthMonitor.MIN_NIGHTS} রাত",
    ) to Palette.Ink
    VitalStatus.MISSING -> tr("No reading last night", "গত রাতে রিডিং নেই") to Palette.Muted
}

@Composable
private fun RecoveryExplained(recovery: Recovery, state: HomeState, profile: Profile) {
    var open by rememberSaveable { mutableStateOf(false) }
    Panel {
        Heading(tr("About Recovery", "রিকভারি সম্পর্কে"))
        when (recovery) {
            is Recovery.Calibrating -> Muted(
                tr(
                    "A score appears after ${recovery.required} earlier nights with HRV and sleeping heart rate. You have ${recovery.nights}.",
                    "HRV আর ঘুমের হার্ট রেটসহ আগের ${recovery.required} রাত জমলে স্কোর আসবে। এখন আছে ${recovery.nights}।",
                ),
            )
            is Recovery.Missing -> {
                val names = recovery.inputs.map {
                    when (it) {
                        Input.HRV -> "HRV"
                        Input.SLEEP_HR -> tr("sleeping heart rate", "ঘুমের হার্ট রেট")
                        Input.SLEEP -> tr("sleep", "ঘুম")
                    }
                }.joinToString()
                Muted(tr("No data for last night: $names. Open Kstyle to sync the band.", "গত রাতের ডেটা নেই: $names। ব্যান্ড sync করতে Kstyle খুলুন।"))
            }
            is Recovery.Ready -> {
                Part("HRV ${recovery.hrvMs.roundToInt()} ms", tr("usual ${recovery.hrvBaseline.mean.roundToInt()} · 40%", "সাধারণত ${recovery.hrvBaseline.mean.roundToInt()} · ৪০%"), recovery.hrvPart)
                Part(
                    tr("Sleeping HR ${recovery.sleepHr.roundToInt()}", "ঘুমের হার্ট রেট ${recovery.sleepHr.roundToInt()}"),
                    tr("usual ${recovery.sleepHrBaseline.mean.roundToInt()} · 30%", "সাধারণত ${recovery.sleepHrBaseline.mean.roundToInt()} · ৩০%"),
                    recovery.sleepHrPart,
                )
                Part(tr("Sleep ${hm(recovery.asleepMin)}", "ঘুম ${hm(recovery.asleepMin)}"), tr("need ${hm(recovery.needMin)} · 30%", "দরকার ${hm(recovery.needMin)} · ৩০%"), recovery.sleepPart)
                RecoveryReasons(state, profile, recovery)
                TextButton(onClick = { open = !open }) { Text(tr("Formula", "সূত্র")) }
                if (open) {
                    Muted(
                        tr(
                            "Compared with your own last 28 days. A draft formula, not a medical measure.",
                            "আপনার নিজের গত ২৮ দিনের সাথে তুলনা। খসড়া সূত্র, চিকিৎসার মাপ নয়।",
                        ),
                    )
                }
            }
        }
    }
}

@Composable
fun Part(label: String, context: String, part: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth()) {
            // Both sides sit on one line of text, though their sizes differ.
            Text(label, Modifier.weight(1f).alignByBaseline(), fontSize = 14.sp)
            Muted(context, Modifier.alignByBaseline())
        }
        Bar(part / 100f)
    }
}

@Composable
private fun CardRow(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@Composable
private fun Legend(color: Color, name: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(color))
        Muted(name)
    }
}
