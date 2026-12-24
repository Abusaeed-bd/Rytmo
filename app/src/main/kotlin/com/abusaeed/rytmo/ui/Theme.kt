package com.abusaeed.rytmo.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object Palette {
    val Bg = Color(0xFF0F1419)
    val Card = Color(0xFF171E25)
    val Elevated = Color(0xFF1F2832)
    val Line = Color(0xFF28343F)
    val Ink = Color(0xFFEEF3F6)
    val Muted = Color(0xFF96A4B2)
    val Mint = Color(0xFF2DD4BF)
    val OnMint = Color(0xFF06231F)
    val Coral = Color(0xFFFB7185)
    val Indigo = Color(0xFF818CF8)
    val Amber = Color(0xFFFBBF24)
}

@Composable
fun RytmoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Palette.Mint,
            onPrimary = Palette.OnMint,
            background = Palette.Bg,
            onBackground = Palette.Ink,
            surface = Palette.Card,
            onSurface = Palette.Ink,
            onSurfaceVariant = Palette.Muted,
            outline = Palette.Line,
        ),
        content = content,
    )
}
