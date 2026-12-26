package com.abusaeed.rytmo.ui

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.abusaeed.rytmo.domain.BodyClock
import com.abusaeed.rytmo.domain.Compare
import com.abusaeed.rytmo.domain.DaySummary
import com.abusaeed.rytmo.domain.Measure
import com.abusaeed.rytmo.domain.Recovery
import com.abusaeed.rytmo.domain.RecoveryScore
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val LONG = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

private class Table(val title: String, val rows: List<List<String>>)

private const val DAYS = 30

/** A one-page summary of the last 30 days, saved wherever the person chooses. */
@Composable
fun ReportCard(days: List<DaySummary>, profile: Profile) {
    val today = LocalDate.now()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var saved by remember { mutableStateOf<Boolean?>(null) }

    val need = profile.sleepNeedMin
    val changes = remember(days, need) { Compare.windows(today, days, DAYS, need) }
    val clockOf = remember(days) { BodyClock.of(today, days, ZoneId.systemDefault()) }

    val title = tr("Abeat Insight report", "Abeat Insight রিপোর্ট")
    val subtitle = listOf(
        profile.name,
        if (profile.age > 0) tr("age ${profile.age}", "বয়স ${profile.age}") else "",
        "${LONG.format(today.minusDays(DAYS - 1L))} – ${LONG.format(today)}",
    ).filter { it.isNotEmpty() }.joinToString(" · ")

    val averages = listOf(listOf("", tr("Last 30 days", "শেষ ৩০ দিন"), tr("30 days before", "আগের ৩০ দিন"))) +
        changes.map { change ->
            listOf(
                measureName(change.measure),
                change.now?.let { measureValue(change.measure, it) } ?: "—",
                change.before?.let { measureValue(change.measure, it) } ?: "—",
            )
        }

    val columns = listOf(Measure.RECOVERY, Measure.ASLEEP, Measure.HRV, Measure.SLEEP_HR, Measure.STEPS)
    val header = listOf(tr("Week", "সপ্তাহ")) + columns.map {
        if (it == Measure.SLEEP_HR) tr("Heart", "হার্ট") else measureName(it)
    }
    val weeks = listOf(header) + (3 downTo 0).map { back ->
        val last = today.minusDays(back * 7L)
        val first = last.minusDays(6)
        val week = days.filter { !it.date.isBefore(first) && !it.date.isAfter(last) }
        listOf("${SHORT.format(first)} – ${SHORT.format(last)}") + columns.map { measure ->
            // Today's steps are not complete yet.
            val whole = if (measure == Measure.STEPS) week.filter { it.date != today } else week
            val values = whole.mapNotNull {
                when (measure) {
                    Measure.RECOVERY -> (RecoveryScore.compute(it.date, days, need) as? Recovery.Ready)?.score?.toDouble()
                    Measure.ASLEEP -> it.asleepMin?.toDouble()
                    Measure.HRV -> it.hrvMs
                    Measure.SLEEP_HR -> it.sleepHr
                    Measure.STEPS -> it.steps?.toDouble()
                    Measure.LOAD -> it.load
                }
            }
            if (values.isEmpty()) "—" else measureValue(measure, values.average())
        }
    }
    val tables = listOfNotNull(
        Table(tr("Averages", "গড়"), averages),
        Table(tr("Week by week", "সপ্তাহ ধরে"), weeks),
        clockOf?.let {
            Table(
                tr("Sleep timing", "ঘুমের সময়"),
                listOf(
                    listOf(tr("Usually asleep", "সাধারণত ঘুমান"), clock(it.bed)),
                    listOf(tr("Usually up", "সাধারণত ওঠেন"), clock(it.wake)),
                    listOf(tr("Bed time varies by", "ঘুমের সময়ের হেরফের"), hm(it.spread)),
                ),
            )
        },
    )
    val notes = listOf(
        tr("A dash means there was not enough data. It is not zero.", "ড্যাশ মানে যথেষ্ট ডেটা নেই। শূন্য নয়।"),
        tr(
            "Readings come from a consumer wristband. Scores are drafts and are not a medical assessment.",
            "রিডিং সাধারণ wristband-এর। স্কোরগুলো খসড়া, চিকিৎসার মূল্যায়ন নয়।",
        ),
    )

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            scope.launch { saved = writeReport(context, uri, title, subtitle, tables, notes) }
        }
    }

    TintCard {
        CardHead(tr("Report", "রিপোর্ট"), Glyph.PEN, Palette.Brand, filled = false)
        Muted(
            tr(
                "A PDF of the last 30 days, to keep or to show a doctor. Whoever has the file can read it.",
                "শেষ ৩০ দিনের PDF, রেখে দেওয়া বা ডাক্তারকে দেখানোর জন্য। ফাইলটা যার কাছে যাবে, সে পড়তে পারবে।",
            ),
        )
        Button(onClick = {
            saved = null
            save.launch("abeat-report-$today.pdf")
        }) { Text(tr("Save PDF", "PDF সেভ করুন")) }
        when (saved) {
            true -> Muted(tr("Saved.", "সেভ হয়েছে।"))
            false -> Muted(tr("Could not save the file.", "ফাইল সেভ করা যায়নি।"))
            null -> Unit
        }
    }
}

private suspend fun writeReport(
    context: Context,
    uri: Uri,
    title: String,
    subtitle: String,
    tables: List<Table>,
    notes: List<String>,
): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        // A4 at 72 points to the inch.
        val width = 595
        val margin = 40f
        val document = PdfDocument()
        try {
            val page = document.startPage(PdfDocument.PageInfo.Builder(width, 842, 1).create())
            val canvas = page.canvas
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            var y = 60f
            fun write(text: String, x: Float, size: Float, bold: Boolean = false, color: Int = 0xFF13291F.toInt(), room: Float = width - margin - x) {
                paint.textSize = size
                paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                paint.color = color
                // Text that would run into the next column is set smaller.
                val long = paint.measureText(text)
                if (long > room) paint.textSize = size * room / long
                canvas.drawText(text, x, y, paint)
            }
            write(title, margin, 22f, bold = true)
            y += 20
            write(subtitle, margin, 11f, color = 0xFF55705F.toInt())
            tables.forEach { table ->
                y += 34
                write(table.title, margin, 14f, bold = true)
                val count = table.rows.first().size
                val first = if (count > 3) 110f else 190f
                val step = if (count > 1) (width - 2 * margin - first) / (count - 1) else 0f
                table.rows.forEachIndexed { r, row ->
                    y += 19
                    row.forEachIndexed { i, cell ->
                        val x = if (i == 0) margin else margin + first + (i - 1) * step
                        write(cell, x, 10.5f, bold = r == 0 && count > 2, room = (if (i == 0) first else step) - 6)
                    }
                    paint.color = 0xFFD8E2D4.toInt()
                    canvas.drawLine(margin, y + 6, width - margin, y + 6, paint)
                }
            }
            y += 36
            notes.forEach {
                write(it, margin, 9.5f, color = 0xFF55705F.toInt())
                y += 15
            }
            document.finishPage(page)
            val stream = context.contentResolver.openOutputStream(uri, "wt")
            requireNotNull(stream).use { document.writeTo(it) }
        } finally {
            document.close()
        }
        true
    }.getOrElse {
        Log.w("Rytmo", "Report failed: ${it.javaClass.simpleName}")
        false
    }
}
