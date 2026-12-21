package com.huawenda.shift.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Composable
fun OriginTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
        }
    }
    CompositionLocalProvider(LocalOriginColors provides colors) {
        MaterialTheme(
            colorScheme = webColorScheme(colors, darkTheme),
            typography = OriginTypography,
            shapes = OriginShapes,
            content = content,
        )
    }
}

/** 把 Web 语义色映射到 Material 3，保证 Dialog / Sheet / 菜单 / 输入框等基础组件与页面同色系。 */
private fun webColorScheme(c: OriginColors, dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c.brand,
        onPrimary = c.onBrand,
        primaryContainer = c.brandContainer,
        onPrimaryContainer = c.brand,
        inversePrimary = c.brand,
        secondary = c.textSecondary,
        onSecondary = c.surface,
        secondaryContainer = c.surfaceSelected,
        onSecondaryContainer = c.textPrimary,
        tertiary = c.brand,
        onTertiary = c.onBrand,
        tertiaryContainer = c.brandContainer,
        onTertiaryContainer = c.brand,
        background = c.canvas,
        onBackground = c.textPrimary,
        surface = c.surface,
        onSurface = c.textPrimary,
        surfaceVariant = c.surfaceVariant,
        onSurfaceVariant = c.textSecondary,
        surfaceTint = c.brand,
        inverseSurface = c.textPrimary,
        inverseOnSurface = c.surface,
        error = c.danger,
        onError = c.onBrand,
        errorContainer = c.dangerContainer,
        onErrorContainer = c.danger,
        outline = c.controlOutline,
        outlineVariant = c.divider,
        scrim = c.scrim,
        surfaceBright = c.surface,
        surfaceDim = c.canvas,
        surfaceContainer = c.surfaceContainer,
        surfaceContainerHigh = c.surface,
        surfaceContainerHighest = c.surfaceSelected,
        surfaceContainerLow = c.surface,
        surfaceContainerLowest = c.surface,
    )
}

object OriginTheme {
    val colors: OriginColors
        @Composable @ReadOnlyComposable get() = LocalOriginColors.current
}
