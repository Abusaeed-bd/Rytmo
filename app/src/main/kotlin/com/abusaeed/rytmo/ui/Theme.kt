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
import com.abusaeed.rytmo.data.Accent
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Frosted glass over a soft backdrop, in the accent the user picked; dark at night, pale by day.
 * [Good], [Warn] and [Bad] are only for how something is going, [Brand] only for the app itself, and
 * every other one names a subject. [dark] and [accent] are set once, before the screen is built.
 * Changing either rebuilds the screen.
 */
object Palette {
    var dark = true
    var accent = Accent.GREEN

    val look get() = lookOf(accent)
    private val tones get() = if (dark) look.night else look.day

    private fun pick(night: Long, day: Long) = Color(if (dark) night else day)

    /** A colour of the accent, see through to the degree given. */
    private fun clear(value: Long, night: Float, day: Float) = Color(value).copy(alpha = if (dark) night else day)

    val Bg get() = Color(tones.bottom)
    /** Solid, for dialogs and menus. Cards on the page are glass, see [glass]. */
    val Card get() = Color(tones.card)
    val Elevated get() = Color(tones.elevated)
    /** Borders and empty tracks. See-through, so it sits well on glass. */
    val Line get() = clear(tones.edge, 0.18f, 0.14f)
    val NavInk get() = Color(tones.navInk)
    val Ink get() = Color(tones.ink)
    val Muted get() = Color(tones.muted)

    val Brand get() = Color(tones.brand)
    val OnBrand get() = Color(tones.onBrand)
    val BrandSoft get() = Color(tones.brandSoft)

    val Good get() = pick(0xFF7FE39A, 0xFF15803D)
    val Warn get() = pick(0xFFF4C45E, 0xFF8F5300)
    val Bad get() = pick(0xFFFF9B90, 0xFFB4232A)

    val Sleep get() = Color(tones.sleep)
    val Rem get() = Color(tones.rem)
    val Deep get() = Color(tones.deep)
    val Awake get() = if (dark) Ink else Color(0xFF9AA6AB)
    val Heart get() = pick(0xFFF3AE9B, 0xFFB4473A)
    val Hrv get() = pick(0xFFD9C2F0, 0xFF74479C)
    val Oxygen get() = pick(0xFF8FD9C8, 0xFF0F766E)
    val Move get() = pick(0xFFF4D58A, 0xFF8A6000)
    val MoveDeep get() = pick(0xFFF2A96B, 0xFFA64B12)
    val Energy get() = pick(0xFFBFE07A, 0xFF4D7C0F)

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

/** Outfit for numbers, Lora for headings, Plus Jakarta Sans for everything else. Bangla uses the phone's font. */
val NumberFont = family(R.font.outfit)
val HeadingFont = FontFamily(Font(R.font.lora_medium, FontWeight.Medium), Font(R.font.lora_semibold, FontWeight.SemiBold))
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
            surfaceContainerLow = Palette.Card,
            surfaceContainerHighest = Palette.Elevated,
            outline = Palette.Line,
        ),
        typography = Typography().inTextFont(),
        content = content,
    )
}
