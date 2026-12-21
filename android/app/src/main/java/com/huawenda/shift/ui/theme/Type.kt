package com.huawenda.shift.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.huawenda.shift.R

/** vivo Sans（4 个字重内置；授权见 assets/licenses/vivo_sans_license.txt） */
val VivoSans = FontFamily(
    Font(R.font.vivo_sans_regular, FontWeight.Normal),
    Font(R.font.vivo_sans_medium, FontWeight.Medium),
    Font(R.font.vivo_sans_demibold, FontWeight.SemiBold),
    Font(R.font.vivo_sans_bold, FontWeight.Bold),
)

private val tnum = TextStyle(fontFeatureSettings = "tnum")

private fun style(size: Int, line: Int, weight: FontWeight, tabular: Boolean = true) =
    TextStyle(
        fontFamily = VivoSans,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = line.sp,
    ).let { if (tabular) it + tnum else it }

/**
 * 字阶与 Web 端 tokens.scss 对齐：页面标题 26 / 分区 17 / 控件 13–14 / 标签 11–12 / 角标 10。
 * 默认所有字阶带 `tnum`（等宽数字），避免金额、计时、天数、日期在数字变化时抖动。
 */
val OriginTypography = Typography(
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
