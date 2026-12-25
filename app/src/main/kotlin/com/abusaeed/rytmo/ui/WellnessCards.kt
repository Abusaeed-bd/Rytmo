package com.abusaeed.rytmo.ui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abusaeed.rytmo.domain.Breath
import com.abusaeed.rytmo.domain.Breathing
import com.abusaeed.rytmo.domain.DaySummary
import com.abusaeed.rytmo.domain.Fitness
import com.abusaeed.rytmo.domain.Pattern4
import java.time.Instant
import java.time.LocalDate
import kotlin.math.abs
import kotlinx.coroutines.delay

@Composable
fun FitnessCard(days: List<DaySummary>, profile: Profile) {
    val today = LocalDate.now()
    val now = remember(days, profile.age) { Fitness.estimate(today, days, profile.age) }
    val before = remember(days, profile.age) { Fitness.estimate(today.minusDays(28), days, profile.age) }
    TintCard {
        CardHead(tr("Fitness estimate", "ফিটনেস অনুমান"), Glyph.BOLT, Palette.Energy)
        if (now == null) {
            Muted(
                tr(
                    "Needs your date of birth and ${Fitness.MIN_NIGHTS} nights of sleeping heart rate.",
                    "জন্ম তারিখ আর ${Fitness.MIN_NIGHTS} রাতের ঘুমের হার্ট রেট লাগবে।",
                ),
            )
        } else {
            Row(verticalAlignment = Alignment.Bottom) {
                BigValue(decimal(now), "ml/kg/min", Palette.Energy, 34)
            }
            if (before != null && abs(now - before) >= 0.5) {
                Muted(
                    tr("Four weeks earlier: ${decimal(before)}", "চার সপ্তাহ আগে: ${decimal(before)}"),
                )
            }
            Muted(
                tr(
                    "Estimated VO₂max from your age and sleeping heart rate only. A real test can differ a lot. Watch the direction, not the number.",
                    "শুধু বয়স আর ঘুমের হার্ট রেট থেকে আন্দাজ করা VO₂max। আসল পরীক্ষায় অনেক আলাদা আসতে পারে। সংখ্যার চেয়ে বাড়ছে না কমছে সেটা দেখুন।",
                ),
            )
        }
    }
}

/** A circle to breathe with. Live heart rate shows beside it while the band is connected. */
@Composable
fun BreathingCard(band: BandController) {
    val state by band.state.collectAsStateWithLifecycle()
    var pattern by rememberSaveable { mutableStateOf(Pattern4.SLOW) }
    var minutes by rememberSaveable { mutableIntStateOf(3) }
    var startedAt by remember { mutableLongStateOf(0L) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var first by remember { mutableStateOf<Int?>(null) }
    var last by remember { mutableStateOf<Int?>(null) }
    var finished by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    val running = startedAt != 0L

    // A reading older than this is not "now".
    val live = state.live?.takeIf { it.time.isAfter(Instant.now().minusSeconds(15)) }?.heartRate

    val view = LocalView.current
    DisposableEffect(running) {
        view.keepScreenOn = running
        onDispose { view.keepScreenOn = false }
    }
    DisposableEffect(Unit) { onDispose { if (listening) band.close() } }

    LaunchedEffect(startedAt) {
        while (startedAt != 0L) {
            elapsed = SystemClock.elapsedRealtime() - startedAt
            if (elapsed >= minutes * 60_000L) {
                startedAt = 0L
                finished = true
            }
            delay(50)
        }
    }
    LaunchedEffect(live, running) {
        if (running && live != null) {
            if (first == null) first = live
            last = live
        }
    }

    TintCard(Palette.Oxygen) {
        CardHead(tr("Breathe", "শ্বাসের ব্যায়াম"), Glyph.DROP, Palette.Oxygen, Motion.BREATHE) {
            if (live != null) BigValue("$live", "bpm", Palette.Heart, 24)
        }
        val moment = Breathing.at(pattern, if (running) elapsed else 0L)
        val color = Palette.Oxygen
        val ring = Palette.Line
        Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(190.dp)) {
                val radius = size.minDimension / 2
                val fill = if (running) 0.45f + 0.55f * moment.fill else 0.6f
                drawCircle(ring, radius)
                drawCircle(color.copy(alpha = 0.35f), radius * fill)
                drawCircle(color.copy(alpha = 0.8f), radius * fill * 0.72f)
            }
            if (running) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        when (moment.breath) {
                            Breath.IN -> tr("Breathe in", "শ্বাস নিন")
                            Breath.OUT -> tr("Breathe out", "শ্বাস ছাড়ুন")
                            else -> tr("Hold", "ধরে রাখুন")
                        },
                        color = Palette.OnBrand, fontFamily = HeadingFont, fontSize = 20.sp,
                    )
                    Text("${moment.secondsLeft}", color = Palette.OnBrand, fontFamily = NumberFont, fontSize = 30.sp)
                }
            }
        }
        if (running) {
            val left = ((minutes * 60_000L - elapsed) / 1000).coerceAtLeast(0)
            Muted(tr("Time left ${left / 60}:${"%02d".format(left % 60)}", "বাকি ${left / 60}:${"%02d".format(left % 60)}"))
            OutlinedButton(onClick = { startedAt = 0L }) { Text(tr("Stop", "থামান")) }
        } else {
            val from = first
            val to = last
            if (finished) {
                Muted(
                    if (from != null && to != null) tr("Done. Heart rate $from → $to bpm.", "শেষ। হার্ট রেট $from → $to bpm।")
                    else tr("Done.", "শেষ।"),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = pattern == Pattern4.SLOW, onClick = { pattern = Pattern4.SLOW }, label = { Text(tr("Slow 4–6", "ধীর ৪–৬")) })
                FilterChip(selected = pattern == Pattern4.BOX, onClick = { pattern = Pattern4.BOX }, label = { Text(tr("Box 4–4–4–4", "বক্স ৪–৪–৪–৪")) })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 3, 5).forEach {
                    FilterChip(selected = minutes == it, onClick = { minutes = it }, label = { Text(tr("$it min", "$it মিনিট")) })
                }
            }
            Button(onClick = {
                first = live
                last = live
                finished = false
                elapsed = 0L
                startedAt = SystemClock.elapsedRealtime()
            }) { Text(tr("Start", "শুরু")) }
            if (live == null && state.address.isNotEmpty()) {
                TextButton(onClick = {
                    listening = true
                    band.read(stay = true)
                }) { Text(tr("Show live heart rate from the band", "ব্যান্ড থেকে live হার্ট রেট দেখান")) }
            }
        }
        Muted(tr("Stop if you feel dizzy or unwell.", "মাথা ঘুরলে বা খারাপ লাগলে থামুন।"))
    }
}
