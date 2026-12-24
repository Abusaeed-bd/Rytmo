package com.abusaeed.rytmo.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

@Composable
fun TodayScreen(
    state: HomeState,
    profile: Profile,
    notes: Notes,
    privacy: Privacy,
    viewModel: HomeViewModel,
    open: (Tab) -> Unit,
) {
    val date = LocalDate.now()
    val zone = ZoneId.systemDefault()
    val day = state.days.on(date)
    val today = state.today
    val recovery = RecoveryScore.compute(date, state.days, profile.sleepNeedMin)
    val sleepScore = day?.let { SleepAnalysis.score(it, profile.sleepNeedMin) }
    val heart = Sources.preferred(today?.readings?.get(DataType.HEART_RATE).orEmpty())
    val exercise = today?.readings?.get(DataType.EXERCISE).orEmpty()

    Title(tr("Your day", "আপনার দিন"))

    if (privacy.askAboutBackup) BackupQuestion(viewModel)

    Panel {
        val (word, color) = recoveryWord(recovery)
        DayDial(
            hours = DayDetail.hourly(heart, zone),
            sleep = Sources.preferredSleep(today?.sleep.orEmpty()).map { minuteOfDay(it.start) to minuteOfDay(it.end) },
            exercise = Sources.preferred(exercise).map {
                minuteOfDay(it.time) to (minuteOfDay(it.time) + it.value.toInt()) % 1440
            },
            now = minuteOfDay(Instant.now()),
            centre = when (recovery) {
                is Recovery.Ready -> recovery.score.toString()
                is Recovery.Calibrating -> "${recovery.nights}/${recovery.required}"
                is Recovery.Missing -> "—"
            },
            centreLabel = word,
            fraction = when (recovery) {
                is Recovery.Ready -> recovery.score / 100f
                is Recovery.Calibrating -> recovery.nights / recovery.required.toFloat()
                is Recovery.Missing -> 0f
            },
            color = color,
            description = tr("Your day on a 24 hour clock", "২৪ ঘণ্টার ঘড়িতে আপনার দিন"),
        )
        Muted(
            tr(
                "Pink: heart rate by hour · Blue: sleep · Yellow: exercise · Centre: Recovery",
                "গোলাপি: ঘণ্টাভিত্তিক হার্ট রেট · নীল: ঘুম · হলুদ: ব্যায়াম · মাঝে: রিকভারি",
            ),
        )
    }

    // Three numbers at a glance, plus steps.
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
    TileRow {
        Tile(tr("Sleep", "ঘুম"), sleepScore?.score?.toString(), Palette.Indigo, day?.asleepMin?.let { hm(it) }) { open(Tab.SLEEP) }
        Tile(
            tr("Load 0–21", "লোড ০–২১"), day?.load?.let { decimal(it) }, Palette.Coral,
            if (profile.age == 0) tr("Add date of birth", "জন্ম তারিখ দিন") else null,
        ) { open(Tab.ACTIVITY) }
    }
    TileRow {
        Tile(
            tr("Energy (draft)", "এনার্জি (খসড়া)"), energy?.last()?.second?.toString(), Palette.Mint,
            energy?.let { tr("from ${it.first().second}", "শুরু ${it.first().second}") },
        ) {}
        Tile(tr("Steps", "পদক্ষেপ"), day?.steps?.let { number(it) }, Palette.Amber, day?.stepsSource?.let { appName(it) }) {
            open(Tab.ACTIVITY)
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

    RecoveryExplained(recovery)
}

@Composable
fun recoveryWord(recovery: Recovery): Pair<String, Color> = when (recovery) {
    is Recovery.Ready -> when (recovery.band) {
        Band.GOOD -> tr("Recovery · good", "রিকভারি · ভালো") to Palette.Mint
        Band.MODERATE -> tr("Recovery · fair", "রিকভারি · মাঝারি") to Palette.Amber
        Band.LOW -> tr("Recovery · low", "রিকভারি · কম") to Palette.Coral
    }
    is Recovery.Calibrating -> tr("Learning you", "শিখছি") to Palette.Amber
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
    VitalStatus.IN_RANGE -> tr("In your usual range", "আপনার স্বাভাবিক সীমায়") to Palette.Mint
    VitalStatus.ABOVE -> tr("Above your usual", "স্বাভাবিকের চেয়ে বেশি") to Palette.Amber
    VitalStatus.BELOW -> tr("Below your usual", "স্বাভাবিকের চেয়ে কম") to Palette.Amber
    VitalStatus.LEARNING -> tr(
        "Learning your range: ${vital.nights}/${HealthMonitor.MIN_NIGHTS} nights",
        "সীমা শিখছি: ${vital.nights}/${HealthMonitor.MIN_NIGHTS} রাত",
    ) to Palette.Ink
    VitalStatus.MISSING -> tr("No reading last night", "গত রাতে রিডিং নেই") to Palette.Muted
}

@Composable
private fun RecoveryExplained(recovery: Recovery) {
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
            Text(label, Modifier.weight(1f), fontSize = 14.sp)
            Muted(context)
        }
        Bar(part / 100f)
    }
}

@Composable
fun TileRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable
fun androidx.compose.foundation.layout.RowScope.Tile(
    title: String,
    value: String?,
    color: Color,
    sub: String?,
    onClick: () -> Unit,
) {
    Panel(Modifier.weight(1f).clickable(onClick = onClick)) {
        Muted(title)
        Text(value ?: "—", color = if (value == null) Palette.Muted else color, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Muted(sub ?: " ")
    }
}
