package com.abusaeed.rytmo.ui

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.abusaeed.rytmo.data.Leafing
import kotlin.math.roundToInt

/** The corner of every card. */
val CardShape = RoundedCornerShape(26.dp)

/**
 * A pane of frosted glass: a faint wash, brighter where the light falls, with a fine bright edge.
 * The page behind it is already soft, so no live blur is needed. [tint] colours a pane that is
 * about one thing or is switched on.
 */
fun Modifier.glass(shape: Shape = CardShape, tint: Color? = null, strong: Boolean = false): Modifier {
    val tones = if (Palette.dark) Palette.look.night else Palette.look.day
    val wash = if (Palette.dark) {
        val light = Color(tones.glass)
        val lift = if (strong) 0.05f else 0f
        listOf(light.copy(alpha = 0.14f + lift), light.copy(alpha = 0.05f + lift), light.copy(alpha = 0.08f + lift))
    } else {
        listOf(Color.White.copy(alpha = 0.90f), Color.White.copy(alpha = 0.66f), Color.White.copy(alpha = 0.78f))
    }
    val edge = if (Palette.dark) {
        val light = Color(tones.edge)
        listOf(light.copy(alpha = 0.34f), light.copy(alpha = 0.09f), light.copy(alpha = 0.20f))
    } else {
        val shade = Color(tones.edge)
        listOf(Color.White, shade.copy(alpha = 0.12f), shade.copy(alpha = 0.16f))
    }
    var glass = clip(shape).background(Brush.linearGradient(wash))
    if (tint != null) glass = glass.background(Brush.linearGradient(listOf(tint.copy(alpha = 0.12f), tint.copy(alpha = 0.02f))))
    return glass.border(1.dp, Brush.linearGradient(edge), shape)
}

/** One leaf of the backdrop: where its stem is, how it turns, how long it is and how soft. */
private class Leaf(val x: Float, val y: Float, val angle: Float, val length: Float, val soft: Float, val alpha: Int)

private val LEAVES = listOf(
    Leaf(1.10f, 0.05f, 148f, 0.82f, 0.014f, 190),
    Leaf(1.14f, 0.19f, 178f, 0.66f, 0.030f, 130),
    Leaf(-0.14f, 0.83f, -38f, 0.92f, 0.022f, 175),
    Leaf(-0.10f, 0.99f, -10f, 0.78f, 0.016f, 135),
    Leaf(1.16f, 0.60f, 214f, 0.56f, 0.040f, 90),
)

/**
 * The page behind everything: a fall of light in the accent colour and, out of focus, leaves, waves
 * or rounds of light. They are painted once, small, and stretched; that softens them further and
 * costs nothing while scrolling.
 */
@Composable
fun Backdrop(modifier: Modifier = Modifier) {
    val dark = Palette.dark
    val accent = Palette.accent
    val look = Palette.look
    val tones = if (dark) look.night else look.day
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val width = with(density) { maxWidth.toPx() }.roundToInt()
        val height = with(density) { maxHeight.toPx() }.roundToInt()
        val art = remember(width, height, dark, accent) { paintArt(width / SCALE, height / SCALE, look.backdrop, tones, dark) }
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(Color(tones.top), Color(tones.mid), Color(tones.bottom))))
            drawRect(
                Brush.radialGradient(
                    listOf(Color(tones.glow).copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(size.width * 0.95f, size.height * 0.03f),
                    radius = size.width * 0.95f,
                ),
            )
            if (art != null) drawImage(art, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
        }
    }
}

private const val SCALE = 5

private fun paintArt(width: Int, height: Int, kind: Leafing, tones: Tones, dark: Boolean) =
    if (width <= 0 || height <= 0) null else {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val from = tones.leafFrom.toInt()
        val to = tones.leafTo.toInt()
        // By day everything behind the glass is fainter.
        val strength = if (dark) 1f else 0.5f
        when (kind) {
            Leafing.LEAVES -> paintLeaves(canvas, paint, width, height, from, to, tones.rib.toInt(), strength)
            Leafing.WAVES -> paintWaves(canvas, paint, width, height, from, to, strength)
            Leafing.ORBS -> paintOrbs(canvas, paint, width, height, from, to, strength)
        }
        bitmap.asImageBitmap()
    }

private fun paintLeaves(
    canvas: android.graphics.Canvas, paint: Paint, width: Int, height: Int, from: Int, to: Int, rib: Int, strength: Float,
) {
    LEAVES.forEach { leaf ->
        val length = leaf.length * width
        val half = length * 0.33f
        canvas.save()
        canvas.translate(leaf.x * width, leaf.y * height)
        canvas.rotate(leaf.angle)
        val shape = Path().apply {
            moveTo(0f, 0f)
            cubicTo(length * 0.20f, -half, length * 0.70f, -half * 1.15f, length, 0f)
            cubicTo(length * 0.68f, half * 1.15f, length * 0.20f, half, 0f, 0f)
            close()
        }
        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(0f, -half, length, half, from, to, Shader.TileMode.CLAMP)
        paint.alpha = (leaf.alpha * strength).roundToInt()
        paint.maskFilter = BlurMaskFilter((leaf.soft * width).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
        canvas.drawPath(shape, paint)
        // The midrib.
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = (width * 0.006f).coerceAtLeast(1f)
        paint.color = rib
        paint.alpha = leaf.alpha / 3
        canvas.drawLine(0f, 0f, length * 0.92f, 0f, paint)
        canvas.restore()
    }
}

/** Three swells across the foot of the page. */
private fun paintWaves(canvas: android.graphics.Canvas, paint: Paint, width: Int, height: Int, from: Int, to: Int, strength: Float) {
    fun wave(top: Float, color: Int, alpha: Int, soft: Float, mirrored: Boolean) {
        val y = top * height
        val swell = width * 0.20f
        val shape = Path().apply {
            moveTo(-width * 0.1f, y)
            cubicTo(width * 0.08f, y - swell, width * 0.28f, y - swell * 0.8f, width * 0.48f, y - swell * 0.1f)
            cubicTo(width * 0.70f, y + swell * 0.7f, width * 0.92f, y + swell * 0.4f, width * 1.1f, y - swell * 0.4f)
            lineTo(width * 1.1f, height * 1.1f)
            lineTo(-width * 0.1f, height * 1.1f)
            close()
        }
        canvas.save()
        if (mirrored) canvas.scale(-1f, 1f, width / 2f, 0f)
        paint.color = color
        paint.alpha = (alpha * strength).roundToInt()
        paint.maskFilter = BlurMaskFilter((soft * width).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
        canvas.drawPath(shape, paint)
        canvas.restore()
    }
    wave(0.76f, from, 100, 0.028f, false)
    wave(0.85f, from, 75, 0.016f, true)
    wave(0.93f, to, 190, 0.011f, false)
}

/** Rounds of light, lit from the upper left. */
private fun paintOrbs(canvas: android.graphics.Canvas, paint: Paint, width: Int, height: Int, from: Int, to: Int, strength: Float) {
    fun orb(x: Float, y: Float, radius: Float, alpha: Int, soft: Float) {
        val cx = x * width
        val cy = y * height
        val r = radius * width
        paint.shader = LinearGradient(cx - r * 0.6f, cy - r * 0.6f, cx + r, cy + r, from, to, Shader.TileMode.CLAMP)
        paint.alpha = (alpha * strength).roundToInt()
        paint.maskFilter = BlurMaskFilter((soft * width).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
        canvas.drawCircle(cx, cy, r, paint)
    }
    orb(0.88f, 0.14f, 0.25f, 140, 0.056f)
    orb(0.08f, 0.76f, 0.31f, 155, 0.066f)
    orb(0.82f, 0.90f, 0.22f, 115, 0.040f)
    orb(0.01f, 0.29f, 0.14f, 80, 0.046f)
}
