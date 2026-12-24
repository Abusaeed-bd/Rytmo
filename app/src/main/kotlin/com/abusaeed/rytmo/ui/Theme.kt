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

/** [dark] is set once, before the screen is built. Changing the theme rebuilds the screen. */
object Palette {
    var dark = true

    private fun pick(night: Long, day: Long) = Color(if (dark) night else day)

    val Bg get() = pick(0xFF061416, 0xFFF3F6F8)
    val Card get() = pick(0xFF0E2123, 0xFFFFFFFF)
    val Elevated get() = pick(0xFF16302F, 0xFFE8EDF1)
    val Line get() = pick(0xFF1F3B3D, 0xFFDAE2E8)
    val Ink get() = pick(0xFFF2FBFA, 0xFF111A21)
    val Muted get() = pick(0xFF8FB0AE, 0xFF5B6975)
    val Mint get() = pick(0xFF3EE6C9, 0xFF0F766E)
    val OnMint get() = pick(0xFF04201D, 0xFFFFFFFF)
    val MintSoft get() = pick(0xFF12403B, 0xFFCCF2EC)
    val Coral get() = pick(0xFFFF7A8A, 0xFFD61F4C)
    val Indigo get() = pick(0xFFA5B4FC, 0xFF4F46E5)
    val Amber get() = pick(0xFFFFB84D, 0xFFB45309)
    val Sky get() = pick(0xFF5EC8FF, 0xFF0369A1)
    val Pink get() = pick(0xFFFF5F87, 0xFFBE185D)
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
            primary = Palette.Mint,
            onPrimary = Palette.OnMint,
            secondaryContainer = Palette.MintSoft,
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
