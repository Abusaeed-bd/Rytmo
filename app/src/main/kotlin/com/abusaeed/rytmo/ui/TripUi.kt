package com.abusaeed.rytmo.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abusaeed.rytmo.background.TripRecorder
import com.abusaeed.rytmo.background.TripService
import com.abusaeed.rytmo.data.Settings
import com.abusaeed.rytmo.data.TripEntity
import com.abusaeed.rytmo.domain.DistanceUnit
import com.abusaeed.rytmo.domain.TripKind
import com.abusaeed.rytmo.domain.TripPoint
import com.abusaeed.rytmo.domain.Trips
import com.abusaeed.rytmo.domain.Units
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun tripName(kind: String): String = when (TripKind.entries.firstOrNull { it.name == kind }) {
    TripKind.WALK -> tr("Walk", "হাঁটা")
    TripKind.RUN -> tr("Run", "দৌড়")
    TripKind.CYCLE -> tr("Cycling", "সাইকেল")
    TripKind.MOTORBIKE -> tr("Motorbike", "মোটরবাইক")
    TripKind.CNG -> tr("CNG / auto", "সিএনজি / অটো")
    TripKind.CAR -> tr("Car", "গাড়ি")
    TripKind.BUS -> tr("Bus", "বাস")
    TripKind.RICKSHAW -> tr("Rickshaw", "রিকশা")
    TripKind.VEHICLE, null -> tr("Vehicle", "যানবাহন")
}

/** The kinds a person can choose from. */
private val CHOICES = TripKind.entries - TripKind.VEHICLE

private val DAY = DateTimeFormatter.ofPattern("d MMM, EEE", Locale.ENGLISH)

private fun dayOf(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

@Composable
private fun dayName(date: LocalDate): String = when (date) {
    LocalDate.now() -> tr("Today", "আজ")
    LocalDate.now().minusDays(1) -> tr("Yesterday", "গতকাল")
    else -> DAY.format(date)
}

private fun speedText(metresASecond: Double, unit: DistanceUnit): String =
    "${decimal(Units.distance(metresASecond * 3600, unit))} ${if (unit == DistanceUnit.KM) "km/h" else "mph"}"

/** Starts a trip by hand: asks the kind, then for location if it is not yet allowed. */
@Composable
private fun rememberStart(): () -> Unit {
    val context = LocalContext.current
    var choosing by rememberSaveable { mutableStateOf(false) }
    var wanted by rememberSaveable { mutableStateOf(TripKind.WALK) }
    var refused by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (TripRecorder.canRecord(context)) TripRecorder.record(context, wanted) else refused = true
    }
    if (choosing) {
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text(tr("What are you starting?", "কী শুরু করছেন?")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    CHOICES.forEach { kind ->
                        Text(
                            tripName(kind.name),
                            Modifier.fillMaxWidth().clickable {
                                choosing = false
                                wanted = kind
                                if (TripRecorder.canRecord(context)) {
                                    TripRecorder.record(context, kind)
                                } else {
                                    ask.launch(TripRecorder.forRecording() + notifications())
                                }
                            }.padding(vertical = 12.dp),
                            fontSize = 16.sp,
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosing = false }) { Text(tr("Cancel", "বাতিল")) } },
        )
    }
    if (refused) PermissionHelp { refused = false }
    return { choosing = true }
}

private fun notifications(): Array<String> =
    if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.POST_NOTIFICATIONS) else emptyArray()

@Composable
private fun PermissionHelp(dismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(tr("Permission needed", "অনুমতি দরকার")) },
        text = {
            Text(
                tr(
                    "In the app's settings, open Permissions. Allow Physical activity, and set Location to \"Allow all the time\" with precise location on.",
                    "অ্যাপের settings-এ Permissions খুলুন। Physical activity অনুমতি দিন, আর Location-এ \"Allow all the time\" ও precise location চালু করুন।",
                ),
            )
        },
        confirmButton = {
            TextButton(onClick = {
                dismiss()
                openAppSettings(context)
            }) { Text(tr("Open settings", "Settings খুলুন")) }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text(tr("Cancel", "বাতিল")) } },
    )
}

private fun openAppSettings(context: Context) {
    runCatching {
        context.startActivity(Intent(ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
    }
}

@Composable
private fun Recording() {
    val context = LocalContext.current
    val live by TripService.live.collectAsStateWithLifecycle()
    val unit = LocalPrefs.current.distanceUnit
    val trip = live ?: return
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                tr("Recording: ${tripName(trip.kind.name)}", "রেকর্ড হচ্ছে: ${tripName(trip.kind.name)}"),
                color = Palette.Move, fontSize = 15.sp, fontWeight = FontWeight.Bold,
            )
            Muted("${distanceText(trip.metres, unit)} · ${tr("since", "শুরু")} ${clock(Instant.ofEpochMilli(trip.start))}")
        }
        Button(onClick = { TripRecorder.stop(context) }) { Text(tr("Stop", "থামান")) }
    }
}

@Composable
private fun TripRow(trip: TripEntity, open: () -> Unit) {
    val unit = LocalPrefs.current.distanceUnit
    Row(
        Modifier.fillMaxWidth().clickable(onClick = open).padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(tripName(trip.kind), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Muted("${dayName(dayOf(trip.startTime))} · ${clock(Instant.ofEpochMilli(trip.startTime))}")
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(distanceText(trip.metres, unit), fontFamily = NumberFont, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Muted(hm(((trip.endTime - trip.startTime) / 60_000).toInt()))
        }
        Text("  ›", color = Palette.Muted, fontSize = 20.sp)
    }
}

/** The short version, on the Activity tab. */
@Composable
fun TripsCard(viewModel: HomeViewModel, open: (Long) -> Unit) {
    val trips by viewModel.trips.collectAsStateWithLifecycle()
    val live by TripService.live.collectAsStateWithLifecycle()
    val start = rememberStart()
    TintCard(Palette.Move) {
        CardHead(tr("Walks and rides", "হাঁটা ও যাতায়াত"), Glyph.ROUTE, Palette.Move)
        Recording()
        if (trips.isEmpty() && live == null) Muted(tr("Nothing recorded yet.", "এখনো কিছু রেকর্ড হয়নি।"), Modifier.padding(top = 6.dp))
        trips.take(3).forEach { TripRow(it) { open(it.id) } }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            if (live == null) TextButton(onClick = start) { Text(tr("Start now", "এখন শুরু করুন")) } else Text("")
            TextButton(onClick = { open(NONE) }) { Text(tr("All and settings ›", "সব ও সেটিং ›")) }
        }
    }
}

/** No trip picked: the list is shown. */
const val NONE = -1L

@Composable
fun TripsScreen(viewModel: HomeViewModel, first: Long, onBack: () -> Unit) {
    val trips by viewModel.trips.collectAsStateWithLifecycle()
    var picked by rememberSaveable { mutableLongStateOf(first) }
    val trip = trips.firstOrNull { it.id == picked }
    BackHandler { if (picked != NONE && first == NONE) picked = NONE else onBack() }

    if (picked != NONE) {
        TextButton(onClick = { if (first == NONE) picked = NONE else onBack() }) { Text(tr("‹ Back", "‹ পেছনে")) }
        if (trip != null) TripDetail(viewModel, trip) { if (first == NONE) picked = NONE else onBack() }
        return
    }

    TextButton(onClick = onBack) { Text(tr("‹ Back", "‹ পেছনে")) }
    Title(tr("Walks and rides", "হাঁটা ও যাতায়াত"))
    Recording()
    AutoDetect()
    val start = rememberStart()
    val live by TripService.live.collectAsStateWithLifecycle()
    if (live == null) Button(onClick = start, Modifier.fillMaxWidth()) { Text(tr("Start recording now", "এখনই রেকর্ড শুরু করুন")) }
    trips.groupBy { dayOf(it.startTime) }.forEach { (date, list) ->
        Section(dayName(date)) {
            list.forEach { item ->
                Column(Modifier.padding(horizontal = 12.dp)) { TripRow(item) { picked = item.id } }
            }
        }
    }
    Muted(
        tr(
            "Paths stay on this phone. They are not in any backup; a backup file keeps only the figures.",
            "পথ শুধু এই ফোনে থাকে। কোনো backup-এ যায় না; backup ফাইলে শুধু হিসাবগুলো থাকে।",
        ),
        Modifier.padding(horizontal = 6.dp),
    )
}

/** The switch for recording on its own, with what it needs explained before anything is asked. */
@Composable
private fun AutoDetect() {
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    var version by remember { mutableIntStateOf(0) }
    var explain by rememberSaveable { mutableStateOf(false) }
    var allTheTime by rememberSaveable { mutableStateOf(false) }
    var help by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { version++ }
    val wanted = remember(version) { settings.autoTrips }
    val ready = remember(version) { TripRecorder.canDetect(context) && TripRecorder.allTheTime(context) }

    fun switchOn() {
        settings.autoTrips = true
        TripRecorder.sync(context)
        version++
    }
    val background = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (TripRecorder.allTheTime(context)) switchOn() else help = true
    }
    val basics = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        when {
            !TripRecorder.canDetect(context) -> help = true
            !TripRecorder.allTheTime(context) -> allTheTime = true
            else -> switchOn()
        }
    }

    Section(tr("On its own", "নিজে থেকে")) {
        SwitchRow(
            tr("Record walks and rides by itself", "হাঁটা ও যাতায়াত নিজে রেকর্ড করবে"),
            wanted && ready,
            { on ->
                if (on) {
                    explain = true
                } else {
                    settings.autoTrips = false
                    TripRecorder.unregister(context)
                    version++
                }
            },
            sub = if (wanted && !ready) {
                tr("A permission is missing. Switch it on again.", "একটা অনুমতি নেই। আবার চালু করুন।")
            } else {
                tr("Off unless you switch it on", "আপনি চালু না করলে বন্ধ থাকবে")
            },
            icon = Glyph.ROUTE,
            tint = Palette.Move,
        )
    }

    if (explain) {
        AlertDialog(
            onDismissRequest = { explain = false },
            title = { Text(tr("Before switching on", "চালু করার আগে")) },
            text = {
                Text(
                    tr(
                        "The phone will tell the app when you walk, run, cycle or ride, and your path is recorded with GPS while it lasts.\n\n" +
                            "• The path stays on this phone. The app sends it nowhere and backups leave it out.\n" +
                            "• A notification shows while recording.\n" +
                            "• It uses some more battery.\n" +
                            "• Android will ask for Physical activity and Location. At the end choose \"Allow all the time\".",
                        "আপনি হাঁটলে, দৌড়ালে, সাইকেল বা গাড়িতে চড়লে ফোন অ্যাপকে জানাবে, আর সেই সময়ের পথ GPS দিয়ে রেকর্ড হবে।\n\n" +
                            "• পথ শুধু এই ফোনে থাকে। অ্যাপ কোথাও পাঠায় না, backup-এও যায় না।\n" +
                            "• রেকর্ড চলার সময় একটা notification দেখাবে।\n" +
                            "• ব্যাটারি কিছুটা বেশি খরচ হবে।\n" +
                            "• Android Physical activity আর Location অনুমতি চাইবে। শেষে \"Allow all the time\" বেছে নিন।",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    explain = false
                    basics.launch(TripRecorder.forDetecting() + notifications())
                }) { Text(tr("Continue", "এগিয়ে যান")) }
            },
            dismissButton = { TextButton(onClick = { explain = false }) { Text(tr("Not now", "এখন না")) } },
        )
    }
    if (allTheTime) {
        AlertDialog(
            onDismissRequest = { allTheTime = false },
            title = { Text(tr("One more step", "আর একটা ধাপ")) },
            text = {
                Text(
                    tr(
                        "To notice a walk or ride while the app is closed, choose \"Allow all the time\" on the next screen.",
                        "অ্যাপ বন্ধ থাকলেও হাঁটা বা যাত্রা ধরতে পরের স্ক্রিনে \"Allow all the time\" বেছে নিন।",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    allTheTime = false
                    if (Build.VERSION.SDK_INT >= 29) background.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                }) { Text(tr("Continue", "এগিয়ে যান")) }
            },
            dismissButton = { TextButton(onClick = { allTheTime = false }) { Text(tr("Cancel", "বাতিল")) } },
        )
    }
    if (help) PermissionHelp { help = false }
}

@Composable
private fun TripDetail(viewModel: HomeViewModel, trip: TripEntity, gone: () -> Unit) {
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val prefs = LocalPrefs.current
    var path by remember(trip.startTime) { mutableStateOf<List<TripPoint>?>(null) }
    var heart by remember(trip.startTime) { mutableStateOf<Int?>(null) }
    var asking by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(trip.startTime) {
        path = viewModel.tripPath(trip.startTime)
        heart = viewModel.heartDuring(trip.startTime, trip.endTime)
    }

    val kind = TripKind.entries.firstOrNull { it.name == trip.kind } ?: TripKind.VEHICLE
    val seconds = (trip.endTime - trip.startTime) / 1000
    val weight = notes.logs.filter { it.type == "weight" }.maxByOrNull { it.time }?.value

    Title(
        tripName(trip.kind),
        "${dayName(dayOf(trip.startTime))} · ${clock(Instant.ofEpochMilli(trip.startTime))} – ${clock(Instant.ofEpochMilli(trip.endTime))}",
    )
    TintCard(Palette.Move) {
        CardHead(tr("Path", "পথ"), Glyph.ROUTE, Palette.Move)
        val points = path
        when {
            points == null -> Muted(tr("Loading…", "আনা হচ্ছে…"))
            points.size < 2 -> Muted(tr("The path is not on this phone.", "এই পথ ফোনে নেই।"))
            else -> RouteDrawing(points)
        }
    }
    Section(tr("Figures", "হিসাব")) {
        SettingRow(tr("Distance", "দূরত্ব"), distanceText(trip.metres, prefs.distanceUnit))
        Divide()
        SettingRow(tr("Time", "সময়"), hm((seconds / 60).toInt()), sub = tr("moving ${hm((trip.movingSec / 60).toInt())}", "চলার মধ্যে ${hm((trip.movingSec / 60).toInt())}"))
        Divide()
        SettingRow(
            tr("Speed while moving", "চলার গড় গতি"),
            if (trip.movingSec > 0) speedText(trip.metres / trip.movingSec, prefs.distanceUnit) else "—",
            sub = tr("fastest ${speedText(trip.topSpeed, prefs.distanceUnit)}", "সর্বোচ্চ ${speedText(trip.topSpeed, prefs.distanceUnit)}"),
        )
        Divide()
        SettingRow(
            tr("Heart rate", "হার্ট রেট"),
            heart?.let { "$it bpm" } ?: "—",
            sub = if (heart == null) tr("No readings from that time", "ওই সময়ের রিডিং নেই") else tr("average", "গড়"),
        )
        if (!kind.ride) {
            Divide()
            val burnt = Trips.calories(kind, trip.movingSec, trip.metres, weight)
            SettingRow(
                tr("Calories (estimate)", "ক্যালরি (আনুমানিক)"),
                burnt?.let { energyText(it, prefs.energyUnit) } ?: "—",
                sub = if (weight == null) tr("Add your weight in Profile", "Profile-এ ওজন দিন") else null,
            )
        }
    }
    Section(tr("Correct it", "ঠিক করুন")) {
        ChoiceRow(
            tr("What it was", "এটা কী ছিল"),
            (CHOICES + TripKind.VEHICLE).map { it.name to tripName(it.name) },
            trip.kind,
        ) { viewModel.renameTrip(trip.id, it) }
        Divide()
        SettingRow(tr("Delete this trip", "এই রেকর্ড মুছুন"), color = Palette.Warn, onClick = { asking = true })
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(tr("Delete this trip?", "এই রেকর্ড মুছবেন?")) },
            text = { Text(tr("Its path and figures are removed.", "এর পথ আর হিসাব মুছে যাবে।")) },
            confirmButton = {
                TextButton(onClick = {
                    asking = false
                    viewModel.deleteTrip(trip)
                    gone()
                }) { Text(tr("Delete", "মুছুন"), color = Palette.Warn) }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(tr("Cancel", "বাতিল")) } },
        )
    }
}

/** The shape of the path, north up. No map is fetched, so nothing about the place leaves the phone. */
@Composable
private fun RouteDrawing(points: List<TripPoint>) {
    var at by remember(points) { mutableIntStateOf(-1) }
    val unit = LocalPrefs.current.distanceUnit
    val line = Palette.Move
    val from = Palette.Brand
    val to = Palette.Heart
    val ink = Palette.Ink
    val label = tr("Shape of the path", "পথের আকার")
    Canvas(
        Modifier.fillMaxWidth().height(240.dp).semantics { contentDescription = label }.scrub { touch ->
            val spots = Trips.outline(points, size.width.toFloat(), size.height.toFloat(), 14.dp.toPx())
            at = spots.indices.minByOrNull { (Offset(spots[it].first, spots[it].second) - touch).getDistanceSquared() } ?: -1
        },
    ) {
        val spots = Trips.outline(points, size.width, size.height, 14.dp.toPx()).map { Offset(it.first, it.second) }
        val path = Path().apply {
            moveTo(spots.first().x, spots.first().y)
            spots.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(path, line.copy(alpha = 0.25f), style = Stroke(10.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, line, style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(from, 7.dp.toPx(), spots.first())
        drawCircle(to, 7.dp.toPx(), spots.last())
        spots.getOrNull(at)?.let {
            drawCircle(ink, 9.dp.toPx(), it, style = Stroke(2.5.dp.toPx()))
        }
    }
    val spot = points.getOrNull(at)
    Readout(
        spot?.let {
            "${clock(Instant.ofEpochMilli(it.time))} · ${speedText(Trips.speedAt(points, at), unit)} · " +
                distanceText(Trips.length(points.subList(0, at + 1)), unit)
        },
        line,
    )
    Muted(tr("North is up. Green is the start, red the end.", "উপরে উত্তর দিক। সবুজ বিন্দু শুরু, লাল বিন্দু শেষ।"))
}
