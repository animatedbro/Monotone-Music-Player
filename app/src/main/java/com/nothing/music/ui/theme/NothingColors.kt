package com.nothing.music.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class NothingPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val divider: Color,
    val border: Color,
    val dotGrid: Color,
    val invertedBg: Color,
    val invertedText: Color
)

val DarkNothingPalette = NothingPalette(
    isDark = true,
    background = Color(0xFF000000),
    surface = Color(0xFF0A0A0A),
    surfaceElevated = Color(0xFF141414),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF9E9E9E),
    textMuted = Color(0xFF555555),
    divider = Color(0xFF222222),
    border = Color(0xFF333333),
    dotGrid = Color(0xFF1C1C1C),
    invertedBg = Color(0xFFFFFFFF),
    invertedText = Color(0xFF000000)
)

val LightNothingPalette = NothingPalette(
    isDark = false,
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFF6F6F6),
    surfaceElevated = Color(0xFFEBEBEB),
    textPrimary = Color(0xFF000000),
    textSecondary = Color(0xFF5A5A5A),
    textMuted = Color(0xFF9A9A9A),
    divider = Color(0xFFE0E0E0),
    border = Color(0xFFC8C8C8),
    dotGrid = Color(0xFFE5E5E5),
    invertedBg = Color(0xFF000000),
    invertedText = Color(0xFFFFFFFF)
)

val NothingRed = Color(0xFFD71921)

val LocalNothingColors = staticCompositionLocalOf { DarkNothingPalette }
