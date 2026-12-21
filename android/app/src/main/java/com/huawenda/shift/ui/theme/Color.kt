package com.huawenda.shift.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * OriginOS 风格语义色。数值来源见 docs/originos-design-system.md §2（浅色为真机实测，深色为建议值）。
 */
@Immutable
data class OriginColors(
    val canvas: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val surfaceContainer: Color,
    val surfaceSelected: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val textDisabled: Color,
    val brand: Color,
    val brandDisabled: Color,
    val brandContainer: Color,
    val onBrand: Color,
    val danger: Color,
    val success: Color,
    val warning: Color,
    val switchTrackOff: Color,
    val scrim: Color,
)

val LightColors = OriginColors(
    canvas = Color(0xFFF2F2F5),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF8F8F9),
    surfaceContainer = Color(0xFFF0F0F0),
    surfaceSelected = Color(0xFFE6E7E7),
    divider = Color(0xFFD9D9D9),
    textPrimary = Color(0xFF191919),
    textSecondary = Color(0xFF7E7E80),
    textTertiary = Color(0xFFB2B2B2),
    textDisabled = Color(0xFFBABABA),
    brand = Color(0xFF0079FF),
    brandDisabled = Color(0xFF5BAFFF),
    brandContainer = Color(0xFFE3F1FF),
    onBrand = Color(0xFFFFFFFF),
    danger = Color(0xFFFF4C4D),
    success = Color(0xFF00AA5E),
    warning = Color(0xFFF4BA00),
    switchTrackOff = Color(0xFFCCCCCC),
    scrim = Color(0x66000000),
)

val DarkColors = OriginColors(
    canvas = Color(0xFF0E0F12),
    surface = Color(0xFF1A1C20),
    surfaceVariant = Color(0xFF24262B),
    surfaceContainer = Color(0xFF2A2D33),
    surfaceSelected = Color(0xFF34373E),
    divider = Color(0xFF2E3137),
    textPrimary = Color(0xFFF2F2F4),
    textSecondary = Color(0xFFA0A3A8),
    textTertiary = Color(0xFF7A7D83),
    textDisabled = Color(0xFF5A5D63),
    brand = Color(0xFF4D9BFF),
    brandDisabled = Color(0xFF3A5E8F),
    brandContainer = Color(0xFF16365F),
    onBrand = Color(0xFFFFFFFF),
    danger = Color(0xFFFF6B6C),
    success = Color(0xFF3AC57D),
    warning = Color(0xFFFFC83D),
    switchTrackOff = Color(0xFF4A4D53),
    scrim = Color(0x99000000),
)

val LocalOriginColors = staticCompositionLocalOf { LightColors }
