package com.abusaeed.rytmo.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abusaeed.rytmo.data.BandPart
import com.abusaeed.rytmo.data.LinkStep
import com.abusaeed.rytmo.domain.StageType
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

/** Reading the BioKoop directly. Kept apart from the everyday screens while it is being tried out. */
@Composable
fun BandScreen(viewModel: HomeViewModel, onBack: () -> Unit) {
    val band = viewModel.band
    val state by band.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { band.look() }
    var showAll by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { band.look() }
    // The line is held only while this screen is in front.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { band.close() }
    DisposableEffect(band) { onDispose { band.close() } }
    BackHandler(onBack = onBack)

    TextButton(onClick = onBack) { Text(tr("‹ Back", "‹ ফিরে যান")) }
    Title(
        tr("BioKoop band", "BioKoop ব্যান্ড"),
        tr("Experimental: read the band without waiting for Kstyle", "পরীক্ষামূলক: Kstyle-এর অপেক্ষা ছাড়া ব্যান্ড থেকে পড়া"),
    )
    TintCard {
        Muted(
            tr(
                "Keep Kstyle OS installed. Abeat Insight only asks the band for its data and changes no setting on it. Keep the band connected (open Kstyle once if it is not).",
                "Kstyle OS রেখে দিন। Abeat Insight ব্যান্ডের কাছে শুধু ডেটা চায়, কোনো সেটিং বদলায় না। ব্যান্ড সংযুক্ত রাখুন (না থাকলে Kstyle একবার খুলুন)।",
            ),
        )
    }

    if (!state.allowed) {
        TintCard {
            Text(tr("Android has to allow Abeat Insight to use nearby devices.", "আশেপাশের ডিভাইস ব্যবহারের অনুমতি লাগবে।"))
            Button(onClick = { if (Build.VERSION.SDK_INT >= 31) permission.launch(Manifest.permission.BLUETOOTH_CONNECT) }) {
                Text(tr("Allow", "অনুমতি দিন"))
            }
        }
        return
    }
    if (!state.bluetoothOn) {
        TintCard {
            Text(tr("Turn Bluetooth on.", "Bluetooth চালু করুন।"))
            TextButton(onClick = band::look) { Text(tr("Check again", "আবার দেখুন")) }
        }
        return
    }

    Section(tr("Your band", "আপনার ব্যান্ড")) {
        if (state.devices.isEmpty()) {
            SettingRow(tr("No device found", "কোনো ডিভাইস পাওয়া যায়নি"), sub = tr("Open Kstyle so the band connects", "Kstyle খুলুন যাতে ব্যান্ড সংযুক্ত হয়"))
        }
        // Only the band, so that earbuds and watches are not in the way.
        val bands = state.devices.filter { it.address == state.address || it.name.contains("biokoop", ignoreCase = true) }
        val shown = if (showAll || bands.isEmpty()) state.devices else bands
        shown.forEachIndexed { index, device ->
            if (index > 0) Divide()
            SettingRow(
                device.name,
                value = if (device.address == state.address) "✓" else null,
                sub = if (device.connected) tr("connected now", "এখন সংযুক্ত") else tr("paired", "পেয়ার করা"),
                onClick = { band.choose(device.address) },
            )
        }
        if (shown.size < state.devices.size) {
            Divide()
            SettingRow(tr("Show all devices", "সব ডিভাইস দেখান"), onClick = { showAll = true })
        }
        Divide()
        SettingRow(tr("Look again", "আবার খুঁজুন"), color = Palette.Brand, onClick = band::look)
    }

    if (state.address.isNotEmpty()) {
        TintCard {
            val status = when (state.step) {
                // The line is closed after a read, which is not a fault.
                LinkStep.NONE -> when {
                    state.reading -> tr("Connecting…", "সংযোগ হচ্ছে…")
                    state.readAt == null -> tr("Not connected", "সংযুক্ত নয়")
                    state.answered.values.any { it } -> tr("Reading finished", "পড়া শেষ")
                    else -> tr("The band did not answer", "ব্যান্ড উত্তর দেয়নি")
                }
                LinkStep.CONNECTING -> tr("Connecting…", "সংযোগ হচ্ছে…")
                LinkStep.FINDING_SERVICE, LinkStep.SUBSCRIBING -> tr("Setting up…", "প্রস্তুত হচ্ছে…")
                LinkStep.READY -> tr("Listening to the band", "ব্যান্ডের কথা শুনছে")
                LinkStep.NO_SERVICE -> tr("This device is not the band", "এই ডিভাইসটি ব্যান্ড নয়")
                LinkStep.LOST -> tr("The connection was lost", "সংযোগ কেটে গেছে")
                LinkStep.FAILED -> tr("Could not connect", "সংযোগ করা যায়নি")
            }
            Text(status, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            if (state.reading) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.readAt?.let { Muted(tr("Read at ${clock(it)}", "পড়া হয়েছে ${clock(it)}")) }
            if (state.partial && !state.reading) {
                Muted(tr("Part of a day could not be understood. Please copy the test report.", "দিনের কিছু ডেটা বোঝা যায়নি। পরীক্ষার রিপোর্ট কপি করে দিন।"))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { band.read(stay = true) }, enabled = !state.reading) { Text(tr("Read now", "এখন পড়ুন")) }
                if (state.step == LinkStep.READY) TextButton(onClick = band::close) { Text(tr("Disconnect", "বিচ্ছিন্ন করুন")) }
            }
        }
    }

    state.live?.let { live ->
        TintCard(Palette.Heart) {
            CardHead(tr("Heart rate now", "এখনকার হার্ট রেট"), Glyph.HEART, Palette.Heart)
            BigValue("${live.heartRate}", "bpm", size = 40)
            Muted(clock(live.time))
        }
    }

    if (state.answered.isNotEmpty()) {
        Section(tr("What the band answered", "ব্যান্ড কী জানাল")) {
            val missing = tr("no answer", "উত্তর আসেনি")
            fun value(part: BandPart, text: String) = if (state.answered[part] == true) text else missing

            SettingRow(tr("Battery", "ব্যাটারি"), value = value(BandPart.BATTERY, state.battery?.let { "$it%" } ?: "—"))
            Divide()
            val night = state.found.sleep.maxByOrNull { it.end }
            val asleep = night?.stages.orEmpty().filter { it.type != StageType.AWAKE }
                .sumOf { Duration.between(it.start, it.end).toMinutes() }.toInt()
            SettingRow(
                tr("Latest sleep", "সর্বশেষ ঘুম"),
                value = value(BandPart.SLEEP, night?.let { hm(asleep) } ?: "—"),
                sub = night?.let { "${clock(it.start)} – ${clock(it.end)}" },
            )
            Divide()
            val hrv = state.found.hrv.maxByOrNull { it.time }
            SettingRow("HRV", value = value(BandPart.MINUTES, hrv?.let { "${it.value.toInt()} ms" } ?: "—"), sub = hrv?.let { clock(it.time) })
            Divide()
            val oxygen = state.found.spo2.maxByOrNull { it.time }
            SettingRow(
                tr("Blood oxygen", "রক্তে অক্সিজেন"),
                value = value(BandPart.MINUTES, oxygen?.let { "${it.value.toInt()}%" } ?: "—"),
                sub = oxygen?.let { clock(it.time) },
            )
            Divide()
            val heart = state.found.heartRate.maxByOrNull { it.time }
            SettingRow(
                tr("Heart rate", "হার্ট রেট"),
                value = value(BandPart.MINUTES, heart?.let { "${it.value.toInt()} bpm" } ?: "—"),
                sub = heart?.let { clock(it.time) },
            )
            Divide()
            val today = LocalDate.now()
            val stress = state.found.stress.filter { it.time.atZone(ZoneId.systemDefault()).toLocalDate() == today }
            SettingRow(
                tr("Stress today (average)", "আজকের stress (গড়)"),
                value = value(BandPart.STRESS, if (stress.isEmpty()) "—" else "${Math.round(stress.map { it.value }.average())}"),
            )
        }
    }

    // The band's own step count, to be held against Kstyle OS before the app relies on it.
    val today = LocalDate.now()
    val hours = state.minutes
        .filter { it.time.atZone(ZoneId.systemDefault()).toLocalDate() == today }
        .groupBy { it.time.atZone(ZoneId.systemDefault()).hour }
        .mapValues { (_, list) -> list.sumOf { it.steps ?: 0 } to list.sumOf { it.metres ?: 0 } }
        .filterValues { it.first > 0 }
        .toSortedMap()
    if (hours.isNotEmpty()) {
        Section(tr("Steps from the band (being checked)", "ব্যান্ডের পদক্ষেপ (যাচাই চলছে)")) {
            hours.forEach { (hour, sum) ->
                SettingRow(hourSpan(hour), value = tr("${sum.first} steps · ${sum.second} m", "${sum.first} পদক্ষেপ · ${sum.second} মি"))
                Divide()
            }
            SettingRow(
                tr("Please compare with Kstyle OS", "Kstyle OS-এর সাথে মিলিয়ে দেখুন"),
                sub = tr(
                    "Only the minutes read just now are counted. These numbers are not added to your totals yet.",
                    "শুধু এইবার পড়া মিনিটগুলো গোনা হয়েছে। সংখ্যাগুলো এখনো মোট হিসাবে যোগ হয় না।",
                ),
            )
        }
    }

    if (state.address.isNotEmpty()) {
        Section(tr("Options", "অপশন")) {
            SwitchRow(
                tr("Read when the app opens", "অ্যাপ খুললে নিজে পড়বে"),
                state.auto,
                band::setAuto,
                sub = tr("At most once in 10 minutes", "১০ মিনিটে সর্বোচ্চ একবার"),
            )
            Divide()
            SettingRow(
                tr("Copy the test report", "পরীক্ষার রিপোর্ট কপি করুন"),
                sub = tr("Counts and times only, no health values", "শুধু গোনা সংখ্যা ও সময়, স্বাস্থ্যের কোনো মান নেই"),
                onClick = { copyReport(context, band.report()) },
            )
        }
    }

    CheckFile(viewModel)
}

/** Saves the readings of each source side by side, with nothing about who they belong to. */
@Composable
private fun CheckFile(viewModel: HomeViewModel) {
    val result by viewModel.checkFileResult.collectAsStateWithLifecycle()
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) {
        if (it != null) viewModel.exportCheck(it)
    }
    Section(tr("Check", "যাচাই")) {
        SettingRow(
            tr("Save the check report", "যাচাই রিপোর্ট সেভ করুন"),
            sub = tr(
                "Kstyle’s and the band’s readings side by side, last 28 days. No name, birth date, journal or logs.",
                "গত ২৮ দিনের Kstyle আর ব্যান্ডের রিডিং পাশাপাশি। নাম, জন্মতারিখ, জার্নাল বা লগ থাকে না।",
            ),
            onClick = { save.launch("abeat-check-${LocalDate.now()}.txt") },
        )
        result?.let {
            Muted(
                if (it == FileResult.SAVED) tr("Saved. It holds health readings, so share it with care.", "সেভ হয়েছে। এতে স্বাস্থ্যের রিডিং আছে, সাবধানে শেয়ার করুন।")
                else tr("That did not work. Try again.", "হয়নি। আবার চেষ্টা করুন।"),
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            )
        }
    }
}

private fun copyReport(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Abeat Insight", text))
    Toast.makeText(context, com.abusaeed.rytmo.R.string.copied, Toast.LENGTH_LONG).show()
}
