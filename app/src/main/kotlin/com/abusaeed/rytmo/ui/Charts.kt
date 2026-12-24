package com.abusaeed.rytmo.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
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
import kotlin.math.abs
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
        sleep.forEach { (from, to) -> ring(138f, from, (to - from + 1440) % 1440, Palette.Sleep, 9f) }
        exercise.forEach { (from, to) -> ring(138f, from, (to - from + 1440) % 1440, Palette.Move, 9f) }
        hours.forEach {
            val minute = it.hour * 60f + 30f
            drawLine(
                Palette.Heart.copy(alpha = 0.38f), point(radius(it.min), minute), point(radius(it.max), minute),
                strokeWidth = 7 * unit, cap = StrokeCap.Round,
            )
            drawCircle(Palette.Heart, 3 * unit, point(radius(it.average), minute))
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

/**
 * A line across a window of time that draws itself, with a light running along it and the highest
 * [peaks] pulsing. Gaps longer than 40 minutes are not joined.
 */
@Composable
fun TimeChart(
    points: List<Pair<Instant, Double>>,
    from: Instant,
    to: Instant,
    ticks: List<Int>,
    color: Color,
    description: String,
    usual: Double? = null,
    peaks: Int = 3,
) {
    val measurer = rememberTextMeasurer()
    val entrance = rememberEntrance(millis = 1800)
    val moving = rememberInfiniteTransition(label = "chart")
    val travel = moving.animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "travel")
    val ping = moving.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearOutSlowInEasing)), label = "ping")
    val sorted = remember(points) { points.sortedBy { it.first } }
    // The highest readings, kept apart so they do not crowd each other.
    val high = remember(sorted, peaks) {
        val chosen = mutableListOf<Int>()
        for (i in sorted.indices.sortedByDescending { sorted[it].second }) {
            if (chosen.size >= peaks) break
            if (chosen.all { abs(it - i) > sorted.size / 8 }) chosen += i
        }
        chosen
    }
    Canvas(Modifier.fillMaxWidth().height(130.dp).semantics { contentDescription = description }) {
        if (sorted.isEmpty()) return@Canvas
        val left = 28.dp.toPx()
        val bottom = size.height - 16.dp.toPx()
        val top = 16.dp.toPx()
        val lowest = minOf(ticks.min().toDouble(), sorted.minOf { it.second })
        val highest = maxOf(ticks.max().toDouble(), sorted.maxOf { it.second })
        val span = (to.epochSecond - from.epochSecond).coerceAtLeast(1).toFloat()
        fun x(time: Instant) = left + (time.epochSecond - from.epochSecond) / span * (size.width - left)
        fun y(value: Double) = bottom - ((value - lowest) / (highest - lowest).coerceAtLeast(1.0)).toFloat() * (bottom - top)

        ticks.forEach {
            drawLine(Palette.Line, Offset(left, y(it.toDouble())), Offset(size.width, y(it.toDouble())))
            drawText(measurer, it.toString(), Offset(0f, y(it.toDouble()) - 7.dp.toPx()), LABEL)
        }
        if (usual != null) {
            drawLine(
                color.copy(alpha = 0.6f), Offset(left, y(usual)), Offset(size.width, y(usual)),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f)),
            )
        }

        val spots = sorted.map { Offset(x(it.first), y(it.second)) }
        fun joined(i: Int) = i > 0 && sorted[i].first.epochSecond - sorted[i - 1].first.epochSecond <= 2400
        val line = Path()
        val area = Path()
        var start = 0
        spots.forEachIndexed { i, spot ->
            if (joined(i)) {
                line.lineTo(spot.x, spot.y)
                area.lineTo(spot.x, spot.y)
            } else {
                if (i > 0) {
                    area.lineTo(spots[i - 1].x, bottom)
                    area.lineTo(spots[start].x, bottom)
                    area.close()
                }
                start = i
                line.moveTo(spot.x, spot.y)
                area.moveTo(spot.x, spot.y)
            }
        }
        area.lineTo(spots.last().x, bottom)
        area.lineTo(spots[start].x, bottom)
        area.close()

        val shown = left + (size.width - left) * entrance.value
        clipRect(right = shown) {
            drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.30f), color.copy(alpha = 0f)), top, bottom))
            drawPath(line, color, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        // The running light: the stretch of the line just behind a point that moves along it.
        if (entrance.value >= 1f && spots.size > 1) {
            val length = 40.dp.toPx()
            val total = (1 until spots.size).sumOf { if (joined(it)) (spots[it] - spots[it - 1]).getDistance().toDouble() else 0.0 }.toFloat()
            val head = travel.value * (total + length)
            val light = Path()
            var covered = 0f
            var drawing = false
            for (i in 1 until spots.size) {
                if (!joined(i)) {
                    drawing = false
                    continue
                }
                val step = (spots[i] - spots[i - 1]).getDistance()
                if (step > 0f && covered + step > head - length && covered < head) {
                    val a = ((head - length - covered) / step).coerceIn(0f, 1f)
                    val b = ((head - covered) / step).coerceIn(0f, 1f)
                    val begin = spots[i - 1] + (spots[i] - spots[i - 1]) * a
                    val end = spots[i - 1] + (spots[i] - spots[i - 1]) * b
                    if (!drawing) light.moveTo(begin.x, begin.y)
                    light.lineTo(end.x, end.y)
                    drawing = true
                }
                covered += step
            }
            drawPath(light, Palette.Ink.copy(alpha = 0.25f), style = Stroke(6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(light, Palette.Ink, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        high.forEachIndexed { order, i ->
            val spot = spots[i]
            if (spot.x > shown) return@forEachIndexed
            val wave = (ping.value + order / 3f) % 1f
            drawCircle(color.copy(alpha = 1f - wave), 3.dp.toPx() + wave * 9.dp.toPx(), spot, style = Stroke(1.5.dp.toPx()))
            drawCircle(Palette.Ink, 3.dp.toPx(), spot)
            centered(
                measurer, sorted[i].second.roundToInt().toString(),
                Offset(spot.x.coerceIn(left + 10.dp.toPx(), size.width - 10.dp.toPx()), spot.y - 10.dp.toPx()),
                TextStyle(color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold),
            )
        }

        drawText(measurer, clock(from), Offset(left, bottom + 3.dp.toPx()), LABEL)
        val end = measurer.measure(clock(to), LABEL)
        drawText(end, topLeft = Offset(size.width - end.size.width, bottom + 3.dp.toPx()))
    }
}

/** One bar per value, growing in and then lit one after another. A missing value leaves a gap. */
@Composable
fun BarChart(
    values: List<Double?>,
    labels: List<String>,
    color: Color,
    description: String,
    showValues: Boolean = false,
    colors: List<Color>? = null,
    format: (Double) -> String = { it.roundToInt().toString() },
) {
    val measurer = rememberTextMeasurer()
    val entrance = rememberEntrance(values)
    val wave = rememberInfiniteTransition(label = "bars")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "wave")
    Canvas(Modifier.fillMaxWidth().height(120.dp).semantics { contentDescription = description }) {
        if (values.isEmpty()) return@Canvas
        val bottom = size.height - 16.dp.toPx()
        val top = if (showValues) 16.dp.toPx() else 4.dp.toPx()
        val high = values.filterNotNull().maxOrNull()?.takeIf { it > 0 } ?: 1.0
        val slot = size.width / values.size
        val width = (slot * 0.62f).coerceAtMost(24.dp.toPx())
        values.forEachIndexed { i, value ->
            val centre = slot * i + slot / 2
            if (value != null) {
                val height = ((value / high).toFloat() * (bottom - top) * entrance.value).coerceAtLeast(3f)
                // A dip in brightness that travels across the bars.
                val distance = abs(wave.value * 1.4f - i / values.size.toFloat())
                val dim = if (distance < 0.12f) 0.45f * (1f - distance / 0.12f) else 0f
                drawRoundRect(
                    (colors?.getOrNull(i) ?: color).copy(alpha = 1f - dim),
                    Offset(centre - width / 2, bottom - height), Size(width, height),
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
    val entrance = rememberEntrance()
    val moving = rememberInfiniteTransition(label = "hours")
    val wave = moving.animateFloat(0f, 1f, infiniteRepeatable(tween(2800, easing = LinearEasing)), label = "wave")
    val ping = moving.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearOutSlowInEasing)), label = "ping")
    Canvas(Modifier.fillMaxWidth().height(140.dp).semantics { contentDescription = description }) {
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
            val middle = y(it.average)
            val grown = entrance.value
            val distance = abs(wave.value * 1.4f - it.hour / 24f)
            val lift = if (distance < 0.1f) 0.35f * (1f - distance / 0.1f) else 0f
            drawLine(
                Palette.Heart.copy(alpha = 0.40f + lift),
                Offset(x, middle + (y(it.min) - middle) * grown), Offset(x, middle + (y(it.max) - middle) * grown),
                strokeWidth = slot * 0.55f, cap = StrokeCap.Round,
            )
            drawCircle(Palette.Ink, slot * 0.18f, Offset(x, middle))
        }
        hours.lastOrNull()?.let {
            val spot = Offset(left + slot * it.hour + slot / 2, y(it.average))
            drawCircle(Palette.Ink.copy(alpha = 1f - ping.value), slot * 0.2f + ping.value * 9.dp.toPx(), spot, style = Stroke(1.5.dp.toPx()))
        }
        listOf(0, 6, 12, 18).forEach {
            drawText(measurer, clock(it * 60), Offset(left + slot * it, bottom + 3.dp.toPx()), LABEL)
        }
    }
}

/** The night as steps between stages, with a line that sweeps across it. */
@Composable
fun Hypnogram(stages: List<StageSpan>, description: String) {
    val measurer = rememberTextMeasurer()
    val entrance = rememberEntrance(millis = 1600)
    val sweep = rememberInfiniteTransition(label = "night")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(4500, easing = LinearEasing)), label = "sweep")
    Canvas(Modifier.fillMaxWidth().height(128.dp).semantics { contentDescription = description }) {
        if (stages.isEmpty()) return@Canvas
        val from = stages.minOf { it.start }
        val to = stages.maxOf { it.end }
        val left = 44.dp.toPx()
        val row = 27.dp.toPx()
        val span = (to.epochSecond - from.epochSecond).coerceAtLeast(1).toFloat()
        fun x(time: Instant) = left + (time.epochSecond - from.epochSecond) / span * (size.width - left)
        val rows = listOf(
            Triple(StageType.AWAKE, "Awake", Palette.Awake),
            Triple(StageType.REM, "REM", Palette.Rem),
            Triple(StageType.LIGHT, "Light", Palette.Sleep),
            Triple(StageType.DEEP, "Deep", Palette.Deep),
        )
        rows.forEachIndexed { i, (_, name, _) -> drawText(measurer, name, Offset(0f, row * i + 5.dp.toPx()), LABEL) }
        val shown = left + (size.width - left) * entrance.value
        clipRect(right = shown) {
            var previous: Float? = null
            stages.sortedBy { it.start }.forEach { stage ->
                val i = rows.indexOfFirst { it.first == stage.type }
                if (i < 0) return@forEach
                val middle = row * i + row / 2
                previous?.let { drawLine(Palette.Line, Offset(x(stage.start), it), Offset(x(stage.start), middle), 1.5.dp.toPx()) }
                previous = middle
                drawRoundRect(
                    rows[i].third, Offset(x(stage.start), row * i + 4.dp.toPx()),
                    Size((x(stage.end) - x(stage.start) - 2).coerceAtLeast(4f), row - 8.dp.toPx()),
                    CornerRadius(10f, 10f),
                )
            }
        }
        if (entrance.value >= 1f) {
            val at = left + (size.width - left) * sweep.value
            drawLine(Palette.Ink.copy(alpha = 0.7f), Offset(at, 2.dp.toPx()), Offset(at, row * 4), 1.5.dp.toPx())
        }
        drawText(measurer, clock(from), Offset(left, row * 4 + 3.dp.toPx()), LABEL)
        val end = measurer.measure(clock(to), LABEL)
        drawText(end, topLeft = Offset(size.width - end.size.width, row * 4 + 3.dp.toPx()))
    }
}

/** Where today's value sits against your own usual range. The dot breathes. */
@Composable
fun RangeBar(value: Double, low: Double, high: Double, color: Color, description: String) {
    val breathe = rememberInfiniteTransition(label = "range")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "breathe")
    Canvas(Modifier.fillMaxWidth().height(16.dp).semantics { contentDescription = description }) {
        val spread = (high - low).coerceAtLeast(0.1)
        val from = minOf(low - spread / 2, value)
        val to = maxOf(high + spread / 2, value)
        val edge = 10.dp.toPx()
        fun x(v: Double) = ((v - from) / (to - from)).toFloat() * (size.width - edge * 2) + edge
        val y = size.height / 2
        drawLine(Palette.Line, Offset(0f, y), Offset(size.width, y), 7.dp.toPx(), StrokeCap.Round)
        drawLine(color.copy(alpha = 0.30f), Offset(x(low), y), Offset(x(high), y), 7.dp.toPx(), StrokeCap.Round)
        drawCircle(color.copy(alpha = 0.30f), 5.dp.toPx() + 3.dp.toPx() * breathe.value, Offset(x(value), y))
        drawCircle(color, 5.dp.toPx(), Offset(x(value), y))
    }
}
