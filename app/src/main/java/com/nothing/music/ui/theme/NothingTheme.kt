package com.nothing.music.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.nothing.music.data.prefs.ThemeMode

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NothingTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.LIGHT -> false
    }

    val basePalette = if (isDark) DarkNothingPalette else LightNothingPalette
    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dyn = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        if (themeMode == ThemeMode.AMOLED) dyn.copy(background = Color.Black, surface = Color(0xFF060606)) else dyn
    } else if (isDark) {
        darkColorScheme(
            primary = basePalette.invertedBg,
            onPrimary = basePalette.invertedText,
            background = if (themeMode == ThemeMode.AMOLED) Color.Black else basePalette.background,
            onBackground = basePalette.textPrimary,
            surface = if (themeMode == ThemeMode.AMOLED) Color.Black else basePalette.surface,
            onSurface = basePalette.textPrimary,
            surfaceVariant = basePalette.surfaceElevated,
            onSurfaceVariant = basePalette.textSecondary,
            outline = basePalette.border,
            outlineVariant = basePalette.divider
        )
    } else {
        lightColorScheme(
            primary = basePalette.invertedBg,
            onPrimary = basePalette.invertedText,
            background = basePalette.background,
            onBackground = basePalette.textPrimary,
            surface = basePalette.surface,
            onSurface = basePalette.textPrimary,
            surfaceVariant = basePalette.surfaceElevated,
            onSurfaceVariant = basePalette.textSecondary,
            outline = basePalette.border,
            outlineVariant = basePalette.divider
        )
    }

    val palette = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        basePalette.copy(
            background = colorScheme.background,
            surface = colorScheme.surface,
            invertedBg = colorScheme.primary,
            invertedText = colorScheme.onPrimary
        )
    } else if (themeMode == ThemeMode.AMOLED) {
        basePalette.copy(background = Color.Black, surface = Color(0xFF050505))
    } else basePalette

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(LocalNothingColors provides palette) {
        MaterialExpressiveTheme(
        motionScheme = MotionScheme.expressive(),
        
            colorScheme = colorScheme,
            typography = NothingMaterialTypography,
            content = content
        )
    }
}
