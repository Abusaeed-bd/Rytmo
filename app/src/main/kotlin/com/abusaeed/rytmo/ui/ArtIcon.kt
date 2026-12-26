package com.abusaeed.rytmo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** How a layer is painted: a line, a solid shape, a line round a faint fill, or a finer line. */
enum class Style { LINE, FILL, SOFT, FINE }

enum class Move { SPIN, SWING, RING, BEAT, PULSE, SHIFT, RISE, BLINK, STEP, GROW, SLIDE, ECHO, DRAW }

/** One layer's movement: it repeats every [period] milliseconds, starting [phase] of the way through. */
class Motion(
    val move: Move,
    val period: Int,
    val amount: Float = 0f,
    val x: Float = 12f,
    val y: Float = 12f,
    val phase: Float = 0f,
    val dx: Float = 0f,
    val dy: Float = 0f,
)

class Layer(val path: String, val style: Style, val motion: Motion? = null)

/** An icon. [clip] keeps a sliding layer, such as water, inside its glass. */
class Art(vararg val layers: Layer, val clip: String? = null)

/** Keep moving, draw itself in once and stay, or stand still. */
enum class Play { LOOP, ONCE, STILL }

private fun shape(data: String) = PathParser().parsePathString(data).toPath()

/** A parsed layer that can also hand out just the first part of its strokes. */
private class Piece(val layer: Layer) {
    val path = shape(layer.path)
    private val part = android.graphics.Path()

    private val length by lazy {
        val measure = android.graphics.PathMeasure(path.asAndroidPath(), false)
        var total = 0f
        do total += measure.length while (measure.nextContour())
        total
    }

    fun upTo(fraction: Float): Path {
        if (fraction >= 1f) return path
        part.rewind()
        var left = length * fraction
        val measure = android.graphics.PathMeasure(path.asAndroidPath(), false)
        do {
            if (left <= 0f) break
            measure.getSegment(0f, min(left, measure.length), part, true)
            left -= measure.length
        } while (measure.nextContour())
        return part.asComposePath()
    }
}

/**
 * Draws [art] in one colour. [tempo], when given, is the length of one heartbeat, so a heart can
 * beat at the wearer's own rate. Nothing moves when animations are turned off on the phone.
 */
@Composable
fun ArtIcon(art: Art, color: Color, size: Dp, modifier: Modifier = Modifier, play: Play = Play.LOOP, tempo: Int? = null) {
    val parts = remember(art) { art.layers.map { Piece(it) } }
    val clip = remember(art) { art.clip?.let(::shape) }
    // Read only while drawing, so a moving icon is redrawn without being recomposed.
    val clock = remember { mutableLongStateOf(0L) }
    if (play == Play.LOOP) {
        LaunchedEffect(Unit) {
            if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
            val start = withFrameMillis { it }
            while (true) withFrameMillis { clock.longValue = it - start }
        }
    }
    val entrance = if (play == Play.ONCE) rememberEntrance(art, 900) else null
    Canvas(modifier.size(size)) {
        val factor = this.size.width / 24f
        val now = clock.longValue
        scale(factor, factor, Offset.Zero) {
            parts.forEach { piece ->
                if (entrance != null) {
                    paint(piece, color, entrance.value, entrance.value)
                } else {
                    animate(piece, color, now, play == Play.LOOP, tempo, clip)
                }
            }
        }
    }
}

private fun DrawScope.animate(piece: Piece, color: Color, now: Long, moving: Boolean, tempo: Int?, clip: Path?) {
    val m = piece.layer.motion
    if (m == null) {
        paint(piece, color)
        return
    }
    val period = if (tempo != null && (m.move == Move.BEAT || m.move == Move.ECHO)) tempo else m.period
    val t = if (moving) ((now % period).toFloat() / period + m.phase) % 1f else 0f
    val wave = sin(t * 2f * PI.toFloat())
    // 0 at rest, 1 halfway through.
    val swell = 0.5f - 0.5f * cos(t * 2f * PI.toFloat())
    val pivot = Offset(m.x, m.y)
    var alpha = 1f
    var drawn = 1f
    var turn = 0f
    var wide = 1f
    var tall = 1f
    var across = 0f
    var down = 0f
    when (m.move) {
        Move.SPIN -> turn = 360f * t
        Move.SWING -> turn = m.amount * wave
        // An alarm clock: a quick rattle that dies away, then quiet.
        Move.RING -> if (t < 0.5f) turn = m.amount * sin(t * 16f * PI.toFloat()) * (1f - t * 2f)
        // Two thumps and a rest.
        Move.BEAT -> {
            val beat = when {
                t < 0.15f -> t / 0.15f
                t < 0.30f -> 1f - (t - 0.15f) / 0.15f
                t < 0.45f -> (t - 0.30f) / 0.30f
                t < 0.60f -> 0.5f - (t - 0.45f) / 0.30f
                else -> 0f
            }
            wide = 1f + m.amount * beat
            tall = wide
        }
        Move.PULSE -> {
            wide = 1f + m.amount * swell
            tall = wide
        }
        Move.SHIFT -> {
            across = m.dx * wave
            down = m.dy * wave
        }
        Move.RISE -> {
            across = m.dx * t
            down = m.dy * t
            if (moving) alpha = sin(PI.toFloat() * t)
        }
        Move.BLINK -> if (moving) alpha = m.amount + (1f - m.amount) * (1f - swell)
        Move.STEP -> if (moving) alpha = if (t < 0.66f) min(1f, t / 0.12f) else maxOf(0.15f, 1f - (t - 0.66f) / 0.2f)
        Move.GROW -> tall = 1f - m.amount * 0.5f * swell
        Move.SLIDE -> across = m.dx * t
        Move.ECHO -> {
            wide = 1f + m.amount * t
            tall = wide
            alpha = if (moving) (1f - t) * 0.7f else 0f
        }
        Move.DRAW -> if (moving) {
            drawn = min(1f, t / 0.6f)
            if (t > 0.85f) alpha = (1f - t) / 0.15f
        }
    }
    val body: DrawScope.() -> Unit = {
        withTransform({
            translate(across, down)
            rotate(turn, pivot)
            scale(wide, tall, pivot)
        }) {
            paint(piece, color, alpha.coerceIn(0f, 1f), drawn, solid = if (m.move == Move.SLIDE) 0.5f else 1f)
        }
    }
    if (m.move == Move.SLIDE && clip != null) clipPath(clip) { body() } else body()
}

private fun DrawScope.paint(piece: Piece, color: Color, alpha: Float = 1f, drawn: Float = 1f, solid: Float = 1f) {
    fun shade(share: Float) = color.copy(alpha = color.alpha * alpha * share)
    fun line(width: Float) = drawPath(piece.upTo(drawn), shade(1f), style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    when (piece.layer.style) {
        Style.FILL -> drawPath(piece.path, shade(solid))
        Style.SOFT -> {
            drawPath(piece.path, shade(0.28f))
            line(1.7f)
        }
        Style.LINE -> line(1.7f)
        Style.FINE -> line(1.15f)
    }
}
