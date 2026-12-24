package com.abusaeed.rytmo.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abusaeed.rytmo.R
import com.abusaeed.rytmo.domain.DataCheck
import com.abusaeed.rytmo.domain.DataType
import com.abusaeed.rytmo.domain.DayData
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DataCheckScreen(viewModel: HomeViewModel, onBack: () -> Unit) {
    val state by viewModel.check.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissions = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { viewModel.loadCheck(state.date) }
    LaunchedEffect(Unit) { viewModel.loadCheck(state.date) }
    BackHandler(onBack = onBack)

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.data_check), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }
        Muted(stringResource(R.string.check_note))

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { viewModel.loadCheck(state.date.minusDays(1)) }) { Text("‹") }
            Spacer(Modifier.weight(1f))
            Text(state.date.toString(), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            OutlinedButton(
                onClick = { viewModel.loadCheck(state.date.plusDays(1)) },
                enabled = state.date.isBefore(LocalDate.now()),
            ) { Text("›") }
        }

        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.failed) Panel { Text(stringResource(R.string.check_failed), color = Palette.Amber) }

        val day = state.data ?: return@Column
        Button(onClick = { copy(context, DataCheck.report(day, ZoneId.systemDefault())) }, Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.copy_report))
        }
        if (day.notAllowed.isNotEmpty() || !day.sleepAllowed) {
            OutlinedButton(onClick = { permissions.launch(viewModel.requestedPermissions) }, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.allow_more))
            }
        }

        SleepPanel(day)
        DataType.entries.forEach { TypePanel(day, it) }

        Panel {
            Text(stringResource(R.string.kstyle_only_title), fontWeight = FontWeight.SemiBold)
            Muted(stringResource(R.string.kstyle_only))
        }
    }
}

private fun copy(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Rytmo", text))
    Toast.makeText(context, R.string.copied, Toast.LENGTH_LONG).show()
}

@Composable
private fun TypePanel(day: DayData, type: DataType) {
    val zone = ZoneId.systemDefault()
    var open by rememberSaveable(type) { mutableStateOf(false) }
    val title = stringResource(
        when (type) {
            DataType.HEART_RATE -> R.string.type_heart_rate
            DataType.HRV -> R.string.type_hrv
            DataType.SPO2 -> R.string.type_spo2
            DataType.RESTING_HR -> R.string.type_resting
            DataType.STEPS -> R.string.type_steps
            DataType.DISTANCE -> R.string.type_distance
            DataType.ACTIVE_KCAL -> R.string.type_kcal
            DataType.EXERCISE -> R.string.type_exercise
        },
    )
    Panel {
        Text("$title (${type.unit})", fontWeight = FontWeight.SemiBold)
        val sources = DataCheck.bySource(day.readings[type].orEmpty())
        if (type in day.notAllowed) {
            Muted(stringResource(R.string.not_allowed))
        } else if (sources.isEmpty()) {
            Muted(stringResource(R.string.no_data))
        } else {
            sources.forEach { s ->
                Text(appName(s.source), color = Palette.Mint, fontSize = 13.sp)
                Muted(
                    stringResource(
                        R.string.count_range, s.readings.size.toString(),
                        DataCheck.time(s.first, zone), DataCheck.time(s.last, zone),
                    ),
                )
                Text(
                    if (type.isTotal) {
                        stringResource(R.string.total, number(s.total))
                    } else {
                        stringResource(R.string.stats, number(s.min), number(s.average), number(s.max))
                    },
                )
                if (open) Readings(DataCheck.readingLines(s.readings, zone, 3))
            }
            TextButton(onClick = { open = !open }) {
                Text(stringResource(if (open) R.string.hide_readings else R.string.show_readings))
            }
        }
    }
}

@Composable
private fun SleepPanel(day: DayData) {
    val zone = ZoneId.systemDefault()
    Panel {
        Text(stringResource(R.string.sleep), fontWeight = FontWeight.SemiBold)
        if (!day.sleepAllowed) {
            Muted(stringResource(R.string.not_allowed))
        } else if (day.sleep.isEmpty()) {
            Muted(stringResource(R.string.no_data))
        }
        day.sleep.sortedBy { it.start }.forEach { session ->
            Text(appName(session.source), color = Palette.Mint, fontSize = 13.sp)
            Text(
                "${DataCheck.time(session.start, zone)} – ${DataCheck.time(session.end, zone)}  " +
                    "(${DataCheck.minutes(session.start, session.end)} min)",
            )
            val totals = session.stages.groupBy { it.type }
                .map { (type, list) -> "$type ${list.sumOf { DataCheck.minutes(it.start, it.end) }}" }
            Muted(totals.joinToString(" · "))
            Readings(
                session.stages.sortedBy { it.start }.joinToString("\n") {
                    "${DataCheck.time(it.start, zone)}  ${it.type}  ${DataCheck.minutes(it.start, it.end)}"
                },
            )
        }
    }
}

@Composable
private fun Readings(text: String) {
    if (text.isNotEmpty()) Text(text, fontSize = 12.sp, lineHeight = 18.sp, fontFamily = FontFamily.Monospace)
}

private fun appName(source: String): String = when (source) {
    "com.kieslect.fashion" -> "Kstyle OS"
    "com.google.android.apps.fitness" -> "Google Fit"
    else -> source
}

private fun number(value: Double): String = String.format(Locale.ENGLISH, "%d", value.roundToInt())
