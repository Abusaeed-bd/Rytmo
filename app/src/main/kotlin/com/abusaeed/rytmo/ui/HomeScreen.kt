package com.abusaeed.rytmo.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abusaeed.rytmo.R
import com.abusaeed.rytmo.domain.Band
import com.abusaeed.rytmo.domain.DaySummary
import com.abusaeed.rytmo.domain.Input
import com.abusaeed.rytmo.domain.Recovery
import com.abusaeed.rytmo.domain.RecoveryScore
import com.abusaeed.rytmo.domain.Sources
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HomeScreen(viewModel: HomeViewModel, onDataCheck: () -> Unit, onToggleLanguage: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissions = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { viewModel.refresh() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }

    val openHealthConnect = {
        runCatching { context.startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)) }
        Unit
    }

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_mark), null, Modifier.size(28.dp), tint = Color.Unspecified)
            Spacer(Modifier.width(10.dp))
            Text("RYTMO", fontWeight = FontWeight.SemiBold, letterSpacing = 5.sp)
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = onToggleLanguage) { Text(stringResource(R.string.other_language)) }
        }

        when (state.phase) {
            Phase.LOADING -> LinearProgressIndicator(Modifier.fillMaxWidth())

            Phase.UNAVAILABLE -> Panel { Text(stringResource(R.string.unavailable)) }

            Phase.NEEDS_PERMISSION -> Panel {
                Text(stringResource(R.string.permission_title), fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                Muted(stringResource(R.string.permission_body))
                Button(onClick = { permissions.launch(viewModel.requestedPermissions) }) {
                    Text(stringResource(R.string.permission_button))
                }
                TextButton(onClick = openHealthConnect) { Text(stringResource(R.string.open_health_connect)) }
            }

            Phase.READY -> {
                OutlinedButton(onClick = onDataCheck, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.data_check))
                }
                Dashboard(state, openHealthConnect, viewModel::refresh)
            }
        }
    }
}

@Composable
private fun Dashboard(state: HomeState, openHealthConnect: () -> Unit, refresh: () -> Unit) {
    val today = LocalDate.now()
    val day = state.days.firstOrNull { it.date == today }
    val recent = state.days.filter { it.date.isAfter(today.minusDays(14)) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.today), fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
            Muted(
                when {
                    state.syncing -> stringResource(R.string.syncing)
                    state.syncedAt != null -> stringResource(R.string.synced_at, clock(state.syncedAt))
                    else -> ""
                },
            )
        }
        TextButton(onClick = refresh, enabled = !state.syncing) { Text(stringResource(R.string.refresh)) }
    }
    if (state.syncing) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (state.failed) Panel { Text(stringResource(R.string.sync_failed), color = Palette.Amber) }
    if (state.partialPermission) {
        Panel {
            Muted(stringResource(R.string.partial_permission))
            TextButton(onClick = openHealthConnect) { Text(stringResource(R.string.open_health_connect)) }
        }
    }

    RecoveryPanel(RecoveryScore.compute(today, state.days))

    val latest = state.heartRate.lastOrNull()
    TileRow {
        Tile(
            title = if (latest == null) stringResource(R.string.heart_rate)
            else stringResource(R.string.heart_rate_at, clock(latest.time)),
            value = latest?.value?.roundToInt()?.toString(),
            unit = "bpm",
        )
        Tile(stringResource(R.string.hrv_sleep), day?.hrvMs?.roundToInt()?.toString(), "ms") {
            Sparkline(recent.mapNotNull { it.hrvMs }, Palette.Mint)
        }
    }
    TileRow {
        Tile(stringResource(R.string.asleep), day?.asleepMin?.let { duration(it) }) {
            day?.inBedMin?.let { Muted(stringResource(R.string.in_bed, duration(it))) }
            Sparkline(recent.mapNotNull { it.asleepMin?.toDouble() }, Palette.Indigo)
        }
        Tile(stringResource(R.string.steps), day?.steps?.toString()) {
            day?.steps?.let { Bar(it / 10_000f, Palette.Amber) }
            day?.stepsSource?.let { Muted(stringResource(R.string.from_source, sourceName(it))) }
        }
    }
    TileRow {
        Tile(stringResource(R.string.spo2_sleep), day?.spo2?.roundToInt()?.toString(), "%")
        Tile(stringResource(R.string.sleep_hr), day?.sleepHr?.roundToInt()?.toString(), "bpm")
    }

    Panel {
        Text(stringResource(R.string.heart_rate_today), fontWeight = FontWeight.SemiBold)
        if (state.heartRate.isEmpty()) {
            Muted(stringResource(R.string.no_heart_rate))
        } else {
            HeartRateChart(state.heartRate, stringResource(R.string.heart_rate_today))
            Muted(stringResource(R.string.chart_note))
        }
    }

    SourceNote(day)
}

@Composable
private fun RecoveryPanel(recovery: Recovery) {
    var showFormula by rememberSaveable { mutableStateOf(false) }
    Panel {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Muted(stringResource(R.string.recovery))
            Spacer(Modifier.height(8.dp))
            when (recovery) {
                is Recovery.Ready -> {
                    val (word, color) = when (recovery.band) {
                        Band.GOOD -> R.string.good to Palette.Mint
                        Band.MODERATE -> R.string.moderate to Palette.Amber
                        Band.LOW -> R.string.low to Palette.Coral
                    }
                    Ring(recovery.score / 100f, color, recovery.score.toString(), stringResource(word))
                }
                is Recovery.Calibrating -> {
                    Ring(
                        recovery.nights / recovery.required.toFloat(), Palette.Amber,
                        "${recovery.nights}/${recovery.required}", stringResource(R.string.calibrating),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.calibrating_note, recovery.required.toString()),
                        color = Palette.Muted, fontSize = 12.sp, textAlign = TextAlign.Center,
                    )
                }
                is Recovery.Missing -> {
                    Ring(0f, Palette.Muted, "—", stringResource(R.string.no_score))
                    Spacer(Modifier.height(8.dp))
                    val names = recovery.inputs.map {
                        when (it) {
                            Input.HRV -> "HRV"
                            Input.SLEEP_HR -> stringResource(R.string.sleep_hr)
                            Input.SLEEP -> stringResource(R.string.sleep)
                        }
                    }
                    Text(
                        stringResource(R.string.missing_note, names.joinToString()),
                        color = Palette.Muted, fontSize = 12.sp, textAlign = TextAlign.Center,
                    )
                }
            }
        }

        if (recovery is Recovery.Ready) {
            Part("HRV ${recovery.hrvMs.roundToInt()} ms", usual(recovery.hrvBaseline.mean.roundToInt().toString()), recovery.hrvPart)
            Part(
                "${stringResource(R.string.sleep_hr)} ${recovery.sleepHr.roundToInt()} bpm",
                usual(recovery.sleepHrBaseline.mean.roundToInt().toString()), recovery.sleepHrPart,
            )
            Part(
                "${stringResource(R.string.sleep)} ${duration(recovery.asleepMin)}",
                stringResource(R.string.need, duration(recovery.needMin)), recovery.sleepPart,
            )
            TextButton(onClick = { showFormula = !showFormula }) { Text(stringResource(R.string.how_calculated)) }
            if (showFormula) {
                Muted(
                    "40% HRV (${recovery.hrvPart}) + 30% ${stringResource(R.string.sleep_hr)} (${recovery.sleepHrPart}) + " +
                        "30% ${stringResource(R.string.sleep)} (${recovery.sleepPart}) = ${recovery.score}",
                )
                Muted(stringResource(R.string.formula_note))
            }
        }
    }
}

@Composable
private fun usual(value: String) = stringResource(R.string.usual, value)

@Composable
private fun Part(label: String, context: String, part: Int) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), fontSize = 14.sp)
        Muted(context)
    }
    Bar(part / 100f)
}

@Composable
private fun TileRow(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
private fun RowScope.Tile(
    title: String,
    value: String?,
    unit: String = "",
    extra: @Composable () -> Unit = {},
) {
    Panel(Modifier.weight(1f).fillMaxHeight()) {
        Muted(title)
        if (value == null) {
            Text(stringResource(R.string.missing), color = Palette.Muted, fontSize = 16.sp)
        } else {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                if (unit.isNotEmpty()) {
                    Spacer(Modifier.width(4.dp))
                    Muted(unit, Modifier.padding(bottom = 3.dp))
                }
            }
        }
        extra()
    }
}

@Composable
private fun SourceNote(day: DaySummary?) {
    val source = day?.sleepSource ?: return
    Muted(stringResource(R.string.sleep_source, sourceName(source)))
}

@Composable
private fun sourceName(source: String): String = when (source) {
    Sources.KSTYLE -> "Kstyle OS"
    Sources.GOOGLE_FIT -> "Google Fit"
    "android" -> stringResource(R.string.phone)
    else -> source
}

@Composable
private fun duration(minutes: Int): String =
    if (minutes % 60 == 0) stringResource(R.string.hours, (minutes / 60).toString())
    else stringResource(R.string.duration, (minutes / 60).toString(), (minutes % 60).toString())

private val CLOCK = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

private fun clock(time: Instant): String = CLOCK.format(time.atZone(ZoneId.systemDefault()))
