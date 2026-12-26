package com.abusaeed.rytmo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Tells where a chart is touched: a tap, or a finger drawn sideways. Up and down still scrolls the page. */
@Composable
fun Modifier.scrub(onAt: PointerInputScope.(Offset) -> Unit): Modifier {
    val latest by rememberUpdatedState(onAt)
    return this
        .pointerInput(Unit) { detectTapGestures(onTap = { latest(this@pointerInput, it) }) }
        .pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragStart = { latest(this@pointerInput, it) },
                onHorizontalDrag = { change, _ ->
                    change.consume()
                    latest(this@pointerInput, change.position)
                },
            )
        }
}

/** The line above a chart that says what is under the finger. It keeps its height, so nothing jumps. */
@Composable
fun Readout(text: String?, color: Color) {
    Row(Modifier.fillMaxWidth().heightIn(min = 36.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (text == null) {
            Text(tr("Touch the chart to see the time", "সময় দেখতে চার্টে আঙুল রাখুন"), color = Palette.Muted, fontSize = 11.sp)
        } else {
            Row(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(color.copy(alpha = 0.18f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                Text(text, color = Palette.Ink, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** A time short enough for a chart's foot: 12a, 3p, or 3:10 between the hours. */
fun shortTime(minuteOfDay: Int): String {
    val m = ((minuteOfDay % 1440) + 1440) % 1440
    val hour = (m / 60 % 12).let { if (it == 0) 12 else it }
    return if (m % 60 == 0) "$hour${if (m < 720) "a" else "p"}" else "$hour:${(m % 60).toString().padStart(2, '0')}"
}

/** "3:00 PM – 4:00 PM" for the hour that starts at [hour]. */
fun hourSpan(hour: Int): String = "${clock(hour * 60)} – ${clock(hour * 60 + 60)}"

private val STEPS = listOf(5, 10, 15, 30, 60, 120, 180, 240, 360)

/** Round times of the clock between [from] and [to], as close together as [gap] allows in [width]. */
fun timeMarks(from: Instant, to: Instant, width: Float, gap: Float): List<Pair<Instant, String>> {
    val minutes = Duration.between(from, to).toMinutes().coerceAtLeast(1)
    val step = (STEPS.firstOrNull { width * it / minutes >= gap } ?: 720).toLong()
    var at = from.atZone(ZoneId.systemDefault()).toLocalDate().atStartOfDay(ZoneId.systemDefault())
    while (!at.toInstant().isAfter(from)) at = at.plusMinutes(step)
    val marks = mutableListOf<Pair<Instant, String>>()
    while (at.toInstant().isBefore(to)) {
        marks += at.toInstant() to shortTime(at.hour * 60 + at.minute)
        at = at.plusMinutes(step)
    }
    return marks
}
