package com.abusaeed.rytmo.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** [dark] is set once, before the screen is built. Changing the theme rebuilds the screen. */
object Palette {
    var dark = true

    private fun pick(night: Long, day: Long) = Color(if (dark) night else day)

    val Bg get() = pick(0xFF0F1419, 0xFFF3F6F8)
    val Card get() = pick(0xFF171E25, 0xFFFFFFFF)
    val Elevated get() = pick(0xFF1F2832, 0xFFE8EDF1)
    val Line get() = pick(0xFF28343F, 0xFFDAE2E8)
    val Ink get() = pick(0xFFEEF3F6, 0xFF111A21)
    val Muted get() = pick(0xFF96A4B2, 0xFF5B6975)
    val Mint get() = pick(0xFF2DD4BF, 0xFF0F766E)
    val OnMint get() = pick(0xFF06231F, 0xFFFFFFFF)
    val MintSoft get() = pick(0xFF1C3D3B, 0xFFCCF2EC)
    val Coral get() = pick(0xFFFB7185, 0xFFD61F4C)
    val Indigo get() = pick(0xFF818CF8, 0xFF4F46E5)
    val Amber get() = pick(0xFFFBBF24, 0xFFB45309)
}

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
        content = content,
    )
}
