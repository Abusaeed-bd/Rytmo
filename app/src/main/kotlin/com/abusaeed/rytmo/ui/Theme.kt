package com.abusaeed.rytmo.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.abusaeed.rytmo.R
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Ocean navy at night, white by day. Each colour has one meaning: [Good], [Warn] and [Bad] are only
 * for how something is going, [Brand] only for the app itself, and every other one names a subject.
 * [dark] is set once, before the screen is built. Changing the theme rebuilds the screen.
 */
object Palette {
    var dark = true

    private fun pick(night: Long, day: Long) = Color(if (dark) night else day)

    val Bg get() = pick(0xFF04121F, 0xFFF2F6FB)
    val Card get() = pick(0xFF0C2236, 0xFFFFFFFF)
    val Elevated get() = pick(0xFF102C45, 0xFFE3ECF5)
    val Line get() = pick(0xFF1C3450, 0xFFD8E3EE)
    val Nav get() = pick(0xFF102C45, 0xFFFFFFFF)
    val NavInk get() = pick(0xFF9DC0DC, 0xFF4F6B82)
    val Ink get() = pick(0xFFF1F8FF, 0xFF0B2033)
    val Muted get() = pick(0xFF86A9C4, 0xFF4F6B82)

    val Brand get() = pick(0xFF38BDF8, 0xFF0369A1)
    val OnBrand get() = pick(0xFF04121F, 0xFFFFFFFF)
    val BrandSoft get() = pick(0xFF0E3A5C, 0xFFD4ECFA)

    val Good get() = pick(0xFF4ADE80, 0xFF15803D)
    val Warn get() = pick(0xFFFFC233, 0xFFB45309)
    val Bad get() = pick(0xFFF87171, 0xFFB91C1C)

    val Sleep get() = pick(0xFFA5B4FC, 0xFF5B4FD6)
    val Rem get() = pick(0xFFC4B5FD, 0xFF8B7CF6)
    val Deep get() = pick(0xFF6D6AE8, 0xFF3F36A8)
    val Awake get() = pick(0xFF94A3B8, 0xFF64748B)
    val Heart get() = pick(0xFFFF6B9A, 0xFFC2255C)
    val Hrv get() = pick(0xFFE879F9, 0xFFA21CAF)
    val Oxygen get() = pick(0xFF2DD4BF, 0xFF0F766E)
    val Move get() = pick(0xFFFF9F5A, 0xFFC2500C)
    val MoveDeep get() = pick(0xFFFF7847, 0xFF9A3412)
    val Energy get() = pick(0xFFA3E635, 0xFF4D7C0F)

    /** Heart rate zones 1 to 5, stronger as the effort rises. */
    fun zone(number: Int) = when (number) {
        1 -> pick(0xFFFFD9BD, 0xFFB8660F)
        2 -> pick(0xFFFFBE8C, 0xFFA8560C)
        3 -> pick(0xFFFF9F5A, 0xFF96480A)
        4 -> pick(0xFFFF7F3F, 0xFF833B08)
        else -> pick(0xFFF2611D, 0xFF6E2F06)
    }
}

@OptIn(ExperimentalTextApi::class)
private fun family(font: Int) = FontFamily(
    listOf(300, 400, 500, 600, 700).map {
        Font(font, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
    },
)

/** Outfit for numbers and names, Plus Jakarta Sans for everything else. Bangla uses the phone's font. */
val NumberFont = family(R.font.outfit)
private val TextFont = family(R.font.jakarta)

private fun Typography.inTextFont() = Typography(
    displayLarge = displayLarge.copy(fontFamily = TextFont),
    displayMedium = displayMedium.copy(fontFamily = TextFont),
    displaySmall = displaySmall.copy(fontFamily = TextFont),
    headlineLarge = headlineLarge.copy(fontFamily = TextFont),
    headlineMedium = headlineMedium.copy(fontFamily = TextFont),
    headlineSmall = headlineSmall.copy(fontFamily = TextFont),
    titleLarge = titleLarge.copy(fontFamily = TextFont),
    titleMedium = titleMedium.copy(fontFamily = TextFont),
    titleSmall = titleSmall.copy(fontFamily = TextFont),
    bodyLarge = bodyLarge.copy(fontFamily = TextFont, letterSpacing = 0.sp),
    bodyMedium = bodyMedium.copy(fontFamily = TextFont),
    bodySmall = bodySmall.copy(fontFamily = TextFont),
    labelLarge = labelLarge.copy(fontFamily = TextFont),
    labelMedium = labelMedium.copy(fontFamily = TextFont),
    labelSmall = labelSmall.copy(fontFamily = TextFont),
)

@Composable
fun RytmoTheme(content: @Composable () -> Unit) {
    val base = if (Palette.dark) darkColorScheme() else lightColorScheme()
    MaterialTheme(
        colorScheme = base.copy(
            primary = Palette.Brand,
            onPrimary = Palette.OnBrand,
            secondaryContainer = Palette.BrandSoft,
            onSecondaryContainer = Palette.Ink,
            background = Palette.Bg,
            onBackground = Palette.Ink,
            surface = Palette.Card,
            onSurface = Palette.Ink,
            onSurfaceVariant = Palette.Muted,
            surfaceVariant = Palette.Elevated,
            surfaceContainer = Palette.Card,
            surfaceContainerHigh = Palette.Card,
            surfaceContainerHighest = Palette.Elevated,
            outline = Palette.Line,
        ),
        typography = Typography().inTextFont(),
        content = content,
    )
}
