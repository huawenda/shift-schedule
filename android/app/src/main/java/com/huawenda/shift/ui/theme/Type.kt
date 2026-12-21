package com.huawenda.shift.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val tnum = TextStyle(fontFeatureSettings = "tnum")

private fun style(size: Int, line: Int, weight: FontWeight, tabular: Boolean = true) =
    TextStyle(
        // 不指定 fontFamily：跟随各机型系统字体（vivo 上即系统自带中文字体）
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = line.sp,
    ).let { if (tabular) it + tnum else it }

/**
 * 字阶：页面标题 26 / 分区 17 / 控件 13–14 / 标签 11–12 / 角标 10。
 * 默认所有字阶带 `tnum`（等宽数字），避免金额、计时、天数、日期在数字变化时抖动。
 */
val AppTypography = Typography(
    displayLarge = style(44, 52, FontWeight.Bold, tabular = true),
    displayMedium = style(34, 40, FontWeight.Bold, tabular = true),
    displaySmall = style(28, 34, FontWeight.Bold, tabular = true),
    headlineLarge = style(28, 36, FontWeight.SemiBold),
    headlineMedium = style(26, 34, FontWeight.SemiBold),
    headlineSmall = style(26, 34, FontWeight.SemiBold),
    titleLarge = style(17, 24, FontWeight.SemiBold),
    titleMedium = style(16, 24, FontWeight.SemiBold),
    titleSmall = style(14, 22, FontWeight.SemiBold),
    bodyLarge = style(16, 24, FontWeight.Normal),
    bodyMedium = style(14, 22, FontWeight.Normal),
    bodySmall = style(12, 18, FontWeight.Normal),
    labelLarge = style(14, 20, FontWeight.Medium),
    labelMedium = style(12, 16, FontWeight.Medium),
    labelSmall = style(11, 14, FontWeight.Medium),
)
