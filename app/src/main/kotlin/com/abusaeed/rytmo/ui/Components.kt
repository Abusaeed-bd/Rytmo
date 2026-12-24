package com.abusaeed.rytmo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abusaeed.rytmo.domain.Sample
import java.time.ZoneId

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Palette.Card)
            .border(1.dp, Palette.Line, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, color = Palette.Muted, fontSize = 12.sp, lineHeight = 17.sp)
}

@Composable
fun Bar(fraction: Float, color: Color = Palette.Mint) {
    val shape = RoundedCornerShape(9.dp)
    Box(Modifier.fillMaxWidth().height(6.dp).clip(shape).background(Palette.Elevated)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(color))
    }
}

@Composable
fun Ring(fraction: Float, color: Color, big: String, small: String) {
    Box(Modifier.size(168.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(168.dp)) {
            val width = 12.dp.toPx()
            val topLeft = Offset(width / 2, width / 2)
            val arc = Size(size.width - width, size.height - width)
            drawArc(Palette.Line, 0f, 360f, false, topLeft, arc, style = Stroke(width))
            if (fraction > 0f) {
                drawArc(color, -90f, 360f * fraction, false, topLeft, arc, style = Stroke(width, cap = StrokeCap.Round))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(big, fontSize = 42.sp, fontWeight = FontWeight.Bold)
            Text(small, color = color, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Small trend line. Days without a value are skipped, not drawn as zero. */
@Composable
fun Sparkline(values: List<Double>, color: Color) {
    if (values.size < 2) return
    Canvas(Modifier.fillMaxWidth().height(22.dp)) {
        val min = values.min()
        val range = (values.max() - min).takeIf { it > 0 } ?: 1.0
        val path = Path()
        values.forEachIndexed { i, value ->
            val x = i / (values.size - 1f) * size.width
            val y = size.height - 2 - ((value - min) / range).toFloat() * (size.height - 4)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(1.5.dp.toPx()))
    }
}

/** One dot per reading across today. Gaps stay empty. */
@Composable
fun HeartRateChart(samples: List<Sample>, description: String) {
    val measurer = rememberTextMeasurer()
    val label = TextStyle(color = Palette.Muted, fontSize = 10.sp)
    val zone = ZoneId.systemDefault()
    Canvas(
        Modifier.fillMaxWidth().height(140.dp).semantics { contentDescription = description },
    ) {
        val left = 28.dp.toPx()
        val bottom = size.height - 18.dp.toPx()
        val top = 6.dp.toPx()
        val low = 40f
        val high = maxOf(160f, (samples.maxOfOrNull { it.value } ?: 0.0).toFloat() + 10f)
        fun y(bpm: Float) = bottom - (bpm.coerceIn(low, high) - low) / (high - low) * (bottom - top)

        listOf(60, 100, 140).forEach { bpm ->
            drawLine(Palette.Line, Offset(left, y(bpm.toFloat())), Offset(size.width, y(bpm.toFloat())))
            drawText(measurer, bpm.toString(), Offset(0f, y(bpm.toFloat()) - 7.dp.toPx()), label)
        }
        listOf(0 to "12 AM", 6 to "6 AM", 12 to "12 PM", 18 to "6 PM").forEach { (hour, text) ->
            drawText(measurer, text, Offset(left + hour / 24f * (size.width - left), bottom + 4.dp.toPx()), label)
        }
        samples.forEach {
            val time = it.time.atZone(zone).toLocalTime()
            val x = left + time.toSecondOfDay() / 86_400f * (size.width - left)
            drawCircle(Palette.Coral, 1.8.dp.toPx(), Offset(x, y(it.value.toFloat())))
        }
    }
}
