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
import kotlin.math.roundToInt

/** The corner of every card. */
val CardShape = RoundedCornerShape(26.dp)

/**
 * A pane of frosted glass: a faint wash, brighter where the light falls, with a fine bright edge.
 * The page behind it is already soft, so no live blur is needed. [tint] colours a pane that is
 * about one thing or is switched on.
 */
fun Modifier.glass(shape: Shape = CardShape, tint: Color? = null, strong: Boolean = false): Modifier {
    val wash = if (Palette.dark) {
        val light = Color(0xFFE2F2D6)
        val lift = if (strong) 0.05f else 0f
        listOf(light.copy(alpha = 0.14f + lift), light.copy(alpha = 0.05f + lift), light.copy(alpha = 0.08f + lift))
    } else {
        listOf(Color.White.copy(alpha = 0.90f), Color.White.copy(alpha = 0.66f), Color.White.copy(alpha = 0.78f))
    }
    val edge = if (Palette.dark) {
        val light = Color(0xFFE6F6D8)
        listOf(light.copy(alpha = 0.34f), light.copy(alpha = 0.09f), light.copy(alpha = 0.20f))
    } else {
        listOf(Color.White, Color(0x1F13291F), Color(0x2913291F))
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
 * The page behind everything: a green fall of light and a few out of focus leaves. The leaves are
 * painted once, small, and stretched; that softens them further and costs nothing while scrolling.
 */
@Composable
fun Backdrop(modifier: Modifier = Modifier) {
    val dark = Palette.dark
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val width = with(density) { maxWidth.toPx() }.roundToInt()
        val height = with(density) { maxHeight.toPx() }.roundToInt()
        val leaves = remember(width, height, dark) { paintLeaves(width / SCALE, height / SCALE, dark) }
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                Brush.verticalGradient(
                    if (dark) listOf(Color(0xFF25473A), Color(0xFF173227), Color(0xFF0C1F18))
                    else listOf(Color(0xFFF7FAF3), Color(0xFFECF3E6), Color(0xFFE2ECDB)),
                ),
            )
            drawRect(
                Brush.radialGradient(
                    listOf((if (dark) Color(0xFF80A670) else Color(0xFFC4DDAE)).copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(size.width * 0.95f, size.height * 0.03f),
                    radius = size.width * 0.95f,
                ),
            )
            if (leaves != null) drawImage(leaves, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
        }
    }
}

private const val SCALE = 5

private fun paintLeaves(width: Int, height: Int, dark: Boolean) =
    if (width <= 0 || height <= 0) null else {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val from = if (dark) 0xFF6B9A61.toInt() else 0xFFA9C98F.toInt()
        val to = if (dark) 0xFF173626.toInt() else 0xFFD6E6C8.toInt()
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
            paint.alpha = if (dark) leaf.alpha else leaf.alpha / 2
            paint.maskFilter = BlurMaskFilter((leaf.soft * width).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
            canvas.drawPath(shape, paint)
            // The midrib.
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = (width * 0.006f).coerceAtLeast(1f)
            paint.color = if (dark) 0xFFA9CB8E.toInt() else 0xFF7FA56B.toInt()
            paint.alpha = leaf.alpha / 3
            canvas.drawLine(0f, 0f, length * 0.92f, 0f, paint)
            canvas.restore()
        }
        bitmap.asImageBitmap()
    }
