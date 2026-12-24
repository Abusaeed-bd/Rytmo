package com.abusaeed.rytmo.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Goes from 0 to 1 once, when the thing first appears. Read it while drawing. */
@Composable
fun rememberEntrance(key: Any? = Unit, millis: Int = 1400): State<Float> {
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) { progress.animateTo(1f, tween(millis, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f))) }
    return progress.asState()
}

/** A rounded card, washed with [tint] if it belongs to one subject. */
@Composable
fun TintCard(tint: Color? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Palette.Card)
            .then(
                if (tint == null) Modifier
                else Modifier.background(Brush.linearGradient(listOf(tint.copy(alpha = 0.16f), tint.copy(alpha = 0.03f)))),
            )
            .border(1.dp, tint?.copy(alpha = 0.24f) ?: Palette.Line, shape)
            .padding(14.dp),
        content = content,
    )
}

/** An icon on a soft square of its own colour. */
@Composable
fun IconChip(glyph: String, color: Color, motion: Motion = Motion.NONE, filled: Boolean = true, period: Int = 1600) {
    MovingIcon(glyph, color, motion, filled, period)
}

@Composable
fun CardHead(
    title: String,
    glyph: String,
    color: Color,
    motion: Motion = Motion.NONE,
    filled: Boolean = true,
    period: Int = 1600,
    trailing: @Composable () -> Unit = {},
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IconChip(glyph, color, motion, filled, period)
        Text(title, Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.Bold)
        trailing()
    }
}

/** A large number with its unit beside it. */
@Composable
fun BigValue(value: String, unit: String = "", color: Color = Palette.Ink, size: Int = 30) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, color = color, fontFamily = NumberFont, fontWeight = FontWeight.SemiBold, fontSize = size.sp, maxLines = 1)
        if (unit.isNotEmpty()) Text(" $unit", Modifier.padding(bottom = (size / 7).dp), color = Palette.Muted, fontSize = 13.sp)
    }
}

/** A short word on a tinted pill. */
@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 4.dp),
        color = color,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
    )
}

/** A bar that fills from the left when it appears. */
@Composable
fun GrowBar(fraction: Float, color: Color, height: Dp = 6.dp) {
    val entrance = rememberEntrance()
    Canvas(Modifier.fillMaxWidth().height(height)) {
        val y = size.height / 2
        val radius = size.height / 2
        drawLine(Palette.Line, Offset(radius, y), Offset(size.width - radius, y), size.height, StrokeCap.Round)
        val end = size.width * fraction.coerceIn(0f, 1f) * entrance.value
        if (end > 0f) drawLine(color, Offset(radius, y), Offset(maxOf(radius, end - radius), y), size.height, StrokeCap.Round)
    }
}

/** Closed rings, one inside the other, each filled to its share. */
@Composable
fun Rings(
    parts: List<Pair<Float, Color>>,
    diameter: Dp,
    description: String,
    centre: @Composable () -> Unit,
) {
    val entrance = rememberEntrance()
    Box(Modifier.size(diameter).semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(diameter)) {
            val width = 11.dp.toPx()
            parts.forEachIndexed { i, (share, color) ->
                val inset = width / 2 + i * (width + 4.dp.toPx())
                val box = Size(size.width - inset * 2, size.height - inset * 2)
                drawArc(color.copy(alpha = 0.16f), 0f, 360f, false, Offset(inset, inset), box, style = Stroke(width))
                val sweep = 360f * share.coerceIn(0f, 1f) * entrance.value
                if (sweep > 0f) drawArc(color, -90f, sweep, false, Offset(inset, inset), box, style = Stroke(width, cap = StrokeCap.Round))
            }
        }
        centre()
    }
}

private val HEADER_DAY = DateTimeFormatter.ofPattern("EEE · d MMM", Locale.ENGLISH)

/** The top of every tab except Today: what it is about, the date and the person. */
@Composable
fun ScreenHeader(tab: Tab, name: String, onProfile: () -> Unit) {
    val (glyph, color, motion) = when (tab) {
        Tab.SLEEP -> Triple(Glyph.MOON, Palette.Sleep, Motion.SWAY)
        Tab.BODY -> Triple(Glyph.PULSE, Palette.Heart, Motion.BREATHE)
        Tab.ACTIVITY -> Triple(Glyph.BOLT, Palette.Move, Motion.BREATHE)
        else -> Triple(Glyph.BARS, Palette.Brand, Motion.NONE)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconChip(glyph, color, motion, filled = tab == Tab.SLEEP || tab == Tab.ACTIVITY, period = 3000)
        Column(Modifier.weight(1f)) {
            Text(
                HEADER_DAY.format(LocalDate.now()).uppercase(Locale.ENGLISH),
                color = Palette.Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp,
            )
            Text(tr(tab.en, tab.bn), fontFamily = NumberFont, fontWeight = FontWeight.Bold, fontSize = 27.sp)
        }
        ProfileButton(name, onProfile)
    }
}

@Composable
fun ProfileButton(name: String, onClick: () -> Unit) {
    Avatar(name, 44, Modifier.clip(CircleShape).border(2.dp, Palette.Brand, CircleShape).clickable(onClick = onClick))
}
