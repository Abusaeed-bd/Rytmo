package com.abusaeed.rytmo.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val DAY = DateTimeFormatter.ofPattern("EEE · d MMM", Locale.ENGLISH)

@Composable
fun Greeting(name: String, onProfile: () -> Unit) {
    val hour = LocalTime.now().hour
    val hello = when (hour) {
        in 5..11 -> tr("Good morning,", "সুপ্রভাত,")
        in 12..16 -> tr("Good afternoon,", "শুভ অপরাহ্ন,")
        else -> tr("Good evening,", "শুভ সন্ধ্যা,")
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(
                DAY.format(LocalDate.now()).uppercase(Locale.ENGLISH),
                color = Palette.Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp,
            )
            Text(hello, fontFamily = NumberFont, fontWeight = FontWeight.Light, fontSize = 27.sp, lineHeight = 33.sp)
            Text(
                name.ifBlank { "Abeat" },
                fontFamily = NumberFont, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Avatar(name, 50, Modifier.clip(CircleShape).border(2.dp, Palette.Brand, CircleShape).clickable(onClick = onProfile))
    }
}

/** Outlines drawn on a 24 by 24 grid. */
object Glyph {
    const val HOME = "M3 11l9-8 9 8M5 10v10h5v-6h4v6h5V10"
    const val MOON = "M20 14.5A8.5 8.5 0 1 1 9.5 4a7 7 0 0 0 10.5 10.5z"
    const val PULSE = "M3 12h4l3-7 4 14 3-7h4"
    const val BOLT = "M13 2L4 14h7l-1 8 9-12h-7z"
    const val BARS = "M4 20V11M10 20V4M16 20v-7M22 20H2"
    const val FLAME = "M13 2c1 4 6 6 6 12a7 7 0 0 1-14 0c0-3 2-5 3-6 0 2 1 3 2 3 2-2 0-5 3-9z"
    const val BATTERY = "M5 7h11a3 3 0 0 1 3 3v4a3 3 0 0 1-3 3H5a3 3 0 0 1-3-3v-4a3 3 0 0 1 3-3zM22 11v2"
    const val WALKER = "M11 4a2 2 0 1 0 4 0a2 2 0 1 0-4 0M13 8l-2 6 3 3v5M11 14l-3 7M12 9l-4 2v3M13 9l3 3h3"
    const val HEART = "M12 21S3 15 3 8.5A4.5 4.5 0 0 1 12 6a4.5 4.5 0 0 1 9 2.5C21 15 12 21 12 21z"
    const val DROP = "M12 2.5S5 10.5 5 15a7 7 0 0 0 14 0c0-4.5-7-12.5-7-12.5z"
    const val CLOCK = "M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0-18zM12 7v5l3 2"
    const val CUP = "M5 8h12v7a5 5 0 0 1-5 5h-2a5 5 0 0 1-5-5zM17 10h1.5a2.5 2.5 0 0 1 0 5H17M8 2v3M12 2v3"
    const val FOOD = "M7 3v8M4 3v5a3 3 0 0 0 6 0V3M7 11v10M17 3c-2 1-3 4-3 8h3v10"
    const val PHONE = "M8 2h8a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2zM11 18h2"
    const val LOCK = "M6 11h12v9H6zM9 11V8a3 3 0 0 1 6 0v3"
    const val FACE = "M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0-18zM8.5 16c2-2.5 5-2.5 7 0M9 9.5h.01M15 9.5h.01"
    const val RULER = "M4 16L16 4l4 4L8 20zM8 12l2 2M11 9l2 2M14 6l2 2"
    const val WEIGHT = "M5 9h14l2 11H3zM9 9a3 3 0 1 1 6 0"
    const val ROUTE = "M6 15a2 2 0 1 0 0 4a2 2 0 0 0 0-4zM18 5a2 2 0 1 0 0 4a2 2 0 0 0 0-4zM8 17h7a3 3 0 0 0 0-6H9a3 3 0 0 1 0-6h7"
    const val CONTRAST = "M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0-18zM12 3v18M12 8h4.5M12 12h7M12 16h4.5"
    const val GLOBE = "M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0-18zM3 12h18M12 3c3 3 3 15 0 18M12 3c-3 3-3 15 0 18"
    const val CALENDAR = "M4 6h16v15H4zM4 10h16M8 3v4M16 3v4"
    const val BAND = "M9 7h6a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H9a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2zM9 7l1-4h4l1 4M9 17l1 4h4l1-4"
    const val SHIELD = "M12 3l8 3v6c0 5-3.5 8-8 9c-4.5-1-8-4-8-9V6zM9 12l2 2 4-4"
    const val SEARCH = "M11 4a7 7 0 1 0 0 14a7 7 0 0 0 0-14zM20 20l-4-4"
    const val SYNC = "M20 11a8 8 0 0 0-14-4M6 3v4h4M4 13a8 8 0 0 0 14 4M18 21v-4h-4"
    const val SUN = "M12 8a4 4 0 1 0 0 8a4 4 0 0 0 0-8zM12 2v2M12 20v2M2 12h2M20 12h2M5 5l1.5 1.5M17.5 17.5L19 19M19 5l-1.5 1.5M6.5 17.5L5 19"
    const val CLOUD = "M7 18a4 4 0 0 1-.5-8A6 6 0 0 1 18 9.5a4.2 4.2 0 0 1-.5 8.5z"
    const val SAVE = "M12 4v11M7 11l5 5 5-5M5 20h14"
    const val RESTORE = "M12 15V4M7 9l5-5 5 5M5 20h14"
    const val EYE_OFF = "M3 3l18 18M10 6c5-.5 9 2.5 11 6c-.6 1.2-1.6 2.5-3 3.5M6.5 7.5C5 8.7 3.7 10.2 3 12c2 4.5 7.5 7 12 5.500"
    const val TRASH = "M4 7h16M9 7V4h6v3M6 7l1 14h10l1-14M10 11v6M14 11v6"
    const val SPARK = "M11 3l2 6 6 2-6 2-2 6-2-6-6-2 6-2zM19 15l1 3 3 1-3 1-1 3-1-3-3-1 3-1z"
}

@Composable
fun GlyphIcon(data: String, color: Color, size: Dp, modifier: Modifier = Modifier, filled: Boolean = false) {
    val path = remember(data) { PathParser().parsePathString(data).toPath() }
    Canvas(modifier.size(size)) {
        val factor = this.size.width / 24f
        scale(factor, factor, Offset.Zero) {
            drawPath(path, color, style = if (filled) Fill else Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** How an icon moves. */
enum class Motion { NONE, SWAY, FLICKER, BOB, BEAT, BREATHE }

@Composable
fun MovingIcon(data: String, color: Color, motion: Motion, filled: Boolean = true, period: Int = 1600) {
    val transition = rememberInfiniteTransition(label = "icon")
    val step by transition.animateFloat(
        0f, 1f,
        infiniteRepeatable(
            keyframes {
                durationMillis = period
                if (motion == Motion.BEAT) {
                    // Two quick thumps, then rest.
                    0f at 0
                    1f at period * 15 / 100
                    0f at period * 30 / 100
                    0.5f at period * 45 / 100
                    0f at period * 60 / 100
                    0f at period
                } else {
                    0f at 0 using FastOutSlowInEasing
                    1f at period / 2 using FastOutSlowInEasing
                    0f at period
                }
            },
        ),
        label = "step",
    )
    Box(
        Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(
            data, color, 20.dp,
            Modifier.graphicsLayer {
                when (motion) {
                    Motion.NONE -> Unit
                    Motion.SWAY -> rotationZ = -12f + 24f * step
                    Motion.FLICKER -> {
                        transformOrigin = TransformOrigin(0.5f, 0.9f)
                        scaleX = 1f + 0.12f * step
                        scaleY = scaleX
                        rotationZ = -5f + 10f * step
                    }
                    Motion.BOB -> translationY = (-2f + 5f * step) * density
                    Motion.BEAT -> {
                        scaleX = 1f + 0.28f * step
                        scaleY = scaleX
                    }
                    Motion.BREATHE -> {
                        alpha = 0.55f + 0.45f * step
                        scaleX = 1f + 0.08f * step
                        scaleY = scaleX
                    }
                }
            },
            filled = filled,
        )
    }
}

/** A heartbeat line with a gap that keeps travelling along it. */
@Composable
fun PulseLine(color: Color, modifier: Modifier, period: Int = 2400) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val phase by transition.animateFloat(
        200f, 0f, infiniteRepeatable(tween(period, easing = LinearEasing), RepeatMode.Restart), label = "phase",
    )
    val path = remember { PathParser().parsePathString("M2 18h38l8-12 12 24 10-18 7 6h53").toPath() }
    Canvas(modifier) {
        scale(size.width / 132f, size.height / 34f, Offset.Zero) {
            drawPath(
                path, color,
                style = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(150f, 50f), phase)),
            )
        }
    }
}

private const val TICKS = 48

private fun DrawScope.ticks(count: Int, color: Color) {
    val unit = size.width / 300f
    val middle = Offset(150f * unit, 150f * unit)
    repeat(count) {
        val angle = (135f + (it + 0.2f) * 270f / TICKS) * PI.toFloat() / 180f
        val direction = Offset(cos(angle), sin(angle))
        drawLine(color, middle + direction * (113f * unit), middle + direction * (139f * unit), strokeWidth = 4f * unit)
    }
}

/** The big open ring. [fraction] is what has been filled so far, so it can grow from zero. */
@Composable
fun ScoreRing(fraction: Float, centre: String, label: String, word: String, color: Color, onReplay: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "glow")
    val glow by transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(2500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "glow",
    )
    val description = "$label $centre, $word"
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(300.dp, 272.dp)
                .semantics { contentDescription = description }
                .clickable(onClick = onReplay),
        ) {
            Canvas(Modifier.size(300.dp)) {
                val unit = size.width / 300f
                drawCircle(
                    Brush.radialGradient(
                        listOf(color.copy(alpha = 0.12f + 0.12f * glow), Color.Transparent),
                        center = Offset(150f * unit, 150f * unit),
                        radius = (150f + 10f * glow) * unit,
                    ),
                    radius = 160f * unit,
                    center = Offset(150f * unit, 150f * unit),
                )
                ticks(TICKS, Palette.Line)
                ticks((TICKS * fraction).roundToInt(), color)
            }
            // Sized in dp, so a large system font does not push the number out of the ring.
            val density = LocalDensity.current
            fun fixed(size: Dp): TextUnit = with(density) { size.toSp() }
            Column(Modifier.fillMaxWidth().padding(top = 62.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label.uppercase(), color = Palette.Muted, fontSize = fixed(11.dp), lineHeight = fixed(16.dp), fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                Text(centre, fontFamily = NumberFont, fontWeight = FontWeight.SemiBold, fontSize = fixed(100.dp), lineHeight = fixed(112.dp))
                Text(
                    word,
                    Modifier.clip(CircleShape).background(color.copy(alpha = 0.16f)).padding(horizontal = 16.dp, vertical = 4.dp),
                    color = color, fontSize = fixed(14.dp), lineHeight = fixed(20.dp), fontWeight = FontWeight.Bold,
                )
                PulseLine(Palette.Brand, Modifier.padding(top = 6.dp).size(132.dp, 34.dp))
            }
        }
    }
}

/** Slides up into place; [index] delays each one a little more than the last. */
@Composable
fun Rise(index: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var shown by rememberSaveable { mutableIntStateOf(0) }
    val progress = remember { Animatable(if (shown == 1) 1f else 0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(600, delayMillis = index * 70, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)))
        shown = 1
    }
    Box(
        modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * 22.dp.toPx()
        },
    ) { content() }
}

@Composable
fun AdviceCard(text: String) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Palette.Card).border(1.dp, Palette.Line, shape).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(Palette.Brand), contentAlignment = Alignment.Center) {
            val transition = rememberInfiniteTransition(label = "spark")
            val step by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "spark")
            GlyphIcon(
                Glyph.SPARK, Palette.OnBrand, 22.dp,
                Modifier.graphicsLayer {
                    alpha = 0.55f + 0.45f * step
                    scaleX = 1f + 0.08f * step
                    scaleY = scaleX
                },
                filled = true,
            )
        }
        Text(text, fontSize = 13.5.sp, lineHeight = 20.sp)
    }
}

/**
 * One number with its icon. [fraction] draws a bar under it, already multiplied by the
 * entrance progress; [extra] replaces the bar.
 */
@Composable
fun MetricCard(
    title: String,
    value: String,
    unit: String,
    sub: String,
    color: Color,
    modifier: Modifier,
    fraction: Float? = null,
    onClick: (() -> Unit)? = null,
    icon: @Composable () -> Unit,
    extra: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .clip(shape)
            .background(Palette.Card)
            .background(Brush.linearGradient(listOf(color.copy(alpha = 0.17f), color.copy(alpha = 0.03f))))
            .border(1.dp, color.copy(alpha = 0.24f), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
            icon()
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Bottom) {
            Text(value, fontFamily = NumberFont, fontWeight = FontWeight.SemiBold, fontSize = 36.sp, maxLines = 1)
            if (unit.isNotEmpty()) Text(" $unit", Modifier.padding(bottom = 8.dp), fontSize = 14.sp, color = Palette.Muted)
        }
        Text(sub, color = Palette.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        // The same height either way, so two cards side by side line up.
        Box(Modifier.fillMaxWidth().height(18.dp), contentAlignment = Alignment.Center) {
            if (extra != null) {
                extra()
            } else {
                val bar = RoundedCornerShape(3.dp)
                Box(Modifier.fillMaxWidth().height(6.dp).clip(bar).background(Palette.Line)) {
                    if (fraction != null) Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(color))
                }
            }
        }
    }
}

private fun Tab.glyph() = when (this) {
    Tab.TODAY -> Glyph.HOME
    Tab.SLEEP -> Glyph.MOON
    Tab.BODY -> Glyph.PULSE
    Tab.ACTIVITY -> Glyph.BOLT
    Tab.INSIGHTS -> Glyph.BARS
}

/** The bar floats above the page; the chosen tab stretches to show its name. */
@Composable
fun FloatingBar(selected: Tab, onSelect: (Tab) -> Unit) {
    val fade = Brush.verticalGradient(listOf(Palette.Bg.copy(alpha = 0f), Palette.Bg.copy(alpha = 0.95f)))
    BoxWithConstraints(Modifier.fillMaxWidth().background(fade).navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 10.dp, top = 4.dp)) {
        val item = 48.dp
        val wide = min(136.dp, maxWidth - 16.dp - item * (Tab.entries.size - 1))
        val shape = RoundedCornerShape(34.dp)
        Row(
            Modifier.fillMaxWidth().clip(shape).background(Palette.Nav).border(1.dp, Palette.Line, shape).padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tab.entries.forEach { tab ->
                val on = tab == selected
                val width by animateDpAsState(
                    if (on) wide else item,
                    spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
                    label = "width",
                )
                val background by animateColorAsState(if (on) Palette.Brand else Palette.Brand.copy(alpha = 0f), label = "background")
                val content = if (on) Palette.OnBrand else Palette.NavInk
                val name = tr(tab.en, tab.bn)
                Row(
                    Modifier
                        .width(width)
                        .height(50.dp)
                        .clip(CircleShape)
                        .background(background)
                        .semantics { contentDescription = name }
                        .clickable { onSelect(tab) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlyphIcon(tab.glyph(), content, 23.dp)
                    if (on) {
                        Text(
                            name, Modifier.padding(start = 8.dp), color = content,
                            fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
