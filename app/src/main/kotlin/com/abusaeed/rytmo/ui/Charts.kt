package com.abusaeed.rytmo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abusaeed.rytmo.domain.HourHeartRate
import com.abusaeed.rytmo.domain.StageSpan
import com.abusaeed.rytmo.domain.StageType
import java.time.Instant
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val LABEL get() = TextStyle(color = Palette.Muted, fontSize = 10.sp)

private fun DrawScope.centered(measurer: TextMeasurer, text: String, at: Offset, style: TextStyle = LABEL) {
    val layout = measurer.measure(text, style)
    drawText(layout, topLeft = Offset(at.x - layout.size.width / 2f, at.y - layout.size.height / 2f))
}

/** A day as a 24 hour clock: heart rate by hour, sleep and exercise, one number in the middle. */
@Composable
fun DayDial(
    hours: List<HourHeartRate>,
    sleep: List<Pair<Int, Int>>,
    exercise: List<Pair<Int, Int>>,
    now: Int,
    centre: String,
    centreLabel: String,
    fraction: Float,
    color: Color,
    description: String,
) {
    val measurer = rememberTextMeasurer()
    Canvas(Modifier.fillMaxWidth().aspectRatio(1f).semantics { contentDescription = description }) {
        val unit = size.width / 320f
        val middle = Offset(size.width / 2, size.height / 2)
        fun point(radius: Float, minute: Float): Offset {
            val angle = minute / 1440f * 2 * Math.PI.toFloat() - Math.PI.toFloat() / 2
            return Offset(middle.x + radius * unit * cos(angle), middle.y + radius * unit * sin(angle))
        }
        fun radius(bpm: Int) = 62f + (bpm.coerceIn(40, 140) - 50) / 80f * 66f
        fun ring(r: Float, from: Int, minutes: Int, c: Color, width: Float, cap: StrokeCap = StrokeCap.Round) {
            drawArc(
                c, from / 1440f * 360f - 90f, minutes / 1440f * 360f, false,
                Offset(middle.x - r * unit, middle.y - r * unit), Size(r * 2 * unit, r * 2 * unit),
                style = Stroke(width * unit, cap = cap),
            )
        }

        listOf(60, 90, 120).forEach {
            drawCircle(
                Palette.Line, radius(it) * unit, middle,
                style = Stroke(unit, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3 * unit, 5 * unit))),
            )
            centered(measurer, it.toString(), point(radius(it), 1335f))
        }
        ring(138f, 0, 1440, Palette.Elevated, 9f, StrokeCap.Butt)
        sleep.forEach { (from, to) -> ring(138f, from, (to - from + 1440) % 1440, Palette.Indigo, 9f) }
        exercise.forEach { (from, to) -> ring(138f, from, (to - from + 1440) % 1440, Palette.Amber, 9f) }
        hours.forEach {
            val minute = it.hour * 60f + 30f
            drawLine(
                Palette.Coral.copy(alpha = 0.38f), point(radius(it.min), minute), point(radius(it.max), minute),
                strokeWidth = 7 * unit, cap = StrokeCap.Round,
            )
            drawCircle(Palette.Coral, 3 * unit, point(radius(it.average), minute))
        }
        drawCircle(Palette.Ink, 5 * unit, point(138f, now.toFloat()))
        listOf(0 to "00", 360 to "06", 720 to "12", 1080 to "18").forEach { (minute, text) ->
            centered(measurer, text, point(153f, minute.toFloat()))
        }
        drawCircle(Palette.Line, 50 * unit, middle, style = Stroke(6 * unit))
        if (fraction > 0f) ring(50f, 0, (fraction * 1440).roundToInt(), color, 6f)
        centered(
            measurer, centre, Offset(middle.x, middle.y - 7 * unit),
            TextStyle(color = Palette.Ink, fontSize = 30.sp, fontWeight = FontWeight.Bold),
        )
        centered(measurer, centreLabel, Offset(middle.x, middle.y + 20 * unit), TextStyle(color = color, fontSize = 11.sp))
    }
}

/** A line across a window of time. Gaps longer than 40 minutes are not joined. */
@Composable
fun TimeChart(
    points: List<Pair<Instant, Double>>,
    from: Instant,
    to: Instant,
    ticks: List<Int>,
    color: Color,
    description: String,
    usual: Double? = null,
) {
    val measurer = rememberTextMeasurer()
    Canvas(Modifier.fillMaxWidth().height(120.dp).semantics { contentDescription = description }) {
        if (points.isEmpty()) return@Canvas
        val left = 28.dp.toPx()
        val bottom = size.height - 16.dp.toPx()
        val top = 6.dp.toPx()
        val low = minOf(ticks.min().toDouble(), points.minOf { it.second })
        val high = maxOf(ticks.max().toDouble(), points.maxOf { it.second })
        val span = (to.epochSecond - from.epochSecond).coerceAtLeast(1).toFloat()
        fun x(time: Instant) = left + (time.epochSecond - from.epochSecond) / span * (size.width - left)
        fun y(value: Double) = bottom - ((value - low) / (high - low).coerceAtLeast(1.0)).toFloat() * (bottom - top)

        ticks.forEach {
            drawLine(Palette.Line, Offset(left, y(it.toDouble())), Offset(size.width, y(it.toDouble())))
            drawText(measurer, it.toString(), Offset(0f, y(it.toDouble()) - 7.dp.toPx()), LABEL)
        }
        if (usual != null) {
            drawLine(
                Palette.Mint, Offset(left, y(usual)), Offset(size.width, y(usual)),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f)),
            )
        }
        val path = Path()
        var previous: Instant? = null
        points.sortedBy { it.first }.forEach { (time, value) ->
            val last = previous
            if (last == null || time.epochSecond - last.epochSecond > 2400) {
                path.moveTo(x(time), y(value))
            } else {
                path.lineTo(x(time), y(value))
            }
            previous = time
        }
        drawPath(path, color, style = Stroke(1.5.dp.toPx()))
        drawText(measurer, clock(from), Offset(left, bottom + 3.dp.toPx()), LABEL)
        val end = measurer.measure(clock(to), LABEL)
        drawText(end, topLeft = Offset(size.width - end.size.width, bottom + 3.dp.toPx()))
    }
}

/** One bar per value, with a label under each if given. A missing value leaves a gap. */
@Composable
fun BarChart(
    values: List<Double?>,
    labels: List<String>,
    color: Color,
    description: String,
    showValues: Boolean = false,
    format: (Double) -> String = { it.roundToInt().toString() },
) {
    val measurer = rememberTextMeasurer()
    Canvas(Modifier.fillMaxWidth().height(110.dp).semantics { contentDescription = description }) {
        if (values.isEmpty()) return@Canvas
        val bottom = size.height - 16.dp.toPx()
        val top = if (showValues) 16.dp.toPx() else 4.dp.toPx()
        val high = values.filterNotNull().maxOrNull()?.takeIf { it > 0 } ?: 1.0
        val slot = size.width / values.size
        val width = (slot * 0.55f).coerceAtMost(22.dp.toPx())
        values.forEachIndexed { i, value ->
            val centre = slot * i + slot / 2
            if (value != null) {
                val height = ((value / high).toFloat() * (bottom - top)).coerceAtLeast(2f)
                drawRoundRect(
                    color, Offset(centre - width / 2, bottom - height), Size(width, height),
                    CornerRadius(width / 3, width / 3),
                )
                if (showValues) centered(measurer, format(value), Offset(centre, bottom - height - 8.dp.toPx()))
            }
            val label = labels.getOrElse(i) { "" }
            if (label.isNotEmpty()) centered(measurer, label, Offset(centre, bottom + 8.dp.toPx()))
        }
    }
}

/** Lowest to highest heart rate of each hour, with the average as a dot. */
@Composable
fun HourlyRange(hours: List<HourHeartRate>, description: String) {
    val measurer = rememberTextMeasurer()
    Canvas(Modifier.fillMaxWidth().height(130.dp).semantics { contentDescription = description }) {
        val left = 28.dp.toPx()
        val bottom = size.height - 16.dp.toPx()
        val top = 6.dp.toPx()
        val high = maxOf(130, hours.maxOfOrNull { it.max } ?: 0)
        fun y(bpm: Int) = bottom - (bpm.coerceIn(40, high) - 40f) / (high - 40f) * (bottom - top)
        val slot = (size.width - left) / 24f
        listOf(60, 90, 120).forEach {
            drawLine(Palette.Line, Offset(left, y(it)), Offset(size.width, y(it)))
            drawText(measurer, it.toString(), Offset(0f, y(it) - 7.dp.toPx()), LABEL)
        }
        hours.forEach {
            val x = left + slot * it.hour + slot / 2
            drawLine(
                Palette.Coral.copy(alpha = 0.45f), Offset(x, y(it.min)), Offset(x, y(it.max)),
                strokeWidth = slot * 0.55f, cap = StrokeCap.Round,
            )
            drawCircle(Palette.Coral, slot * 0.22f, Offset(x, y(it.average)))
        }
        listOf(0, 6, 12, 18).forEach {
            drawText(measurer, clock(it * 60), Offset(left + slot * it, bottom + 3.dp.toPx()), LABEL)
        }
    }
}

@Composable
fun Hypnogram(stages: List<StageSpan>, description: String) {
    val measurer = rememberTextMeasurer()
    Canvas(Modifier.fillMaxWidth().height(116.dp).semantics { contentDescription = description }) {
        if (stages.isEmpty()) return@Canvas
        val from = stages.minOf { it.start }
        val to = stages.maxOf { it.end }
        val left = 44.dp.toPx()
        val row = 24.dp.toPx()
        val span = (to.epochSecond - from.epochSecond).coerceAtLeast(1).toFloat()
        fun x(time: Instant) = left + (time.epochSecond - from.epochSecond) / span * (size.width - left)
        val rows = listOf(
            Triple(StageType.AWAKE, "Awake", Palette.Amber),
            Triple(StageType.REM, "REM", Color(0xFF60A5FA)),
            Triple(StageType.LIGHT, "Light", Palette.Indigo),
            Triple(StageType.DEEP, "Deep", Color(0xFF5B5FD6)),
        )
        rows.forEachIndexed { i, (type, name, color) ->
            drawText(measurer, name, Offset(0f, row * i + 4.dp.toPx()), LABEL)
            stages.filter { it.type == type }.forEach {
                drawRoundRect(
                    color, Offset(x(it.start), row * i + 2.dp.toPx()),
                    Size((x(it.end) - x(it.start) - 2).coerceAtLeast(4f), row - 5.dp.toPx()),
                    CornerRadius(8f, 8f),
                )
            }
        }
        drawText(measurer, clock(from), Offset(left, row * 4 + 3.dp.toPx()), LABEL)
        val end = measurer.measure(clock(to), LABEL)
        drawText(end, topLeft = Offset(size.width - end.size.width, row * 4 + 3.dp.toPx()))
    }
}

/** Where today's value sits against your own usual range. */
@Composable
fun RangeBar(value: Double, low: Double, high: Double, color: Color, description: String) {
    Canvas(Modifier.fillMaxWidth().height(14.dp).semantics { contentDescription = description }) {
        val spread = (high - low).coerceAtLeast(0.1)
        val from = minOf(low - spread / 2, value)
        val to = maxOf(high + spread / 2, value)
        fun x(v: Double) = ((v - from) / (to - from)).toFloat() * (size.width - 14f) + 7f
        val y = size.height / 2
        drawLine(Palette.Elevated, Offset(0f, y), Offset(size.width, y), 8f, StrokeCap.Round)
        drawLine(Palette.Line, Offset(x(low), y), Offset(x(high), y), 12f, StrokeCap.Round)
        drawCircle(color, 9f, Offset(x(value), y))
    }
}
