package com.huawenda.shift.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.huawenda.shift.domain.model.ShiftType

/** 一对前景 / 背景语义色（班次色块、便笺、角标共用）。 */
data class ShiftTone(val bg: Color, val ink: Color)

/** 班次六色：底色 / 墨色两组，浅深各一套。 */
@Composable
fun shiftTone(shift: ShiftType): ShiftTone {
    val dark = AppTheme.colors == DarkColors
    return when (shift) {
        ShiftType.DAY -> if (dark) ShiftTone(Color(0xFF10344A), Color(0xFF8FD8F5)) else ShiftTone(Color(0xFFDFF3FF), Color(0xFF02689F))
        ShiftType.NIGHT -> if (dark) ShiftTone(Color(0xFF1B3358), Color(0xFFA9C8F2)) else ShiftTone(Color(0xFF1E3A5F), Color(0xFFEEF4FB))
        ShiftType.REST -> if (dark) ShiftTone(Color(0xFF10382A), Color(0xFF7FD9A8)) else ShiftTone(Color(0xFFDCFCE7), Color(0xFF047857))
        ShiftType.DAY_SPECIAL -> if (dark) ShiftTone(Color(0xFF3D3110), Color(0xFFF0C66E)) else ShiftTone(Color(0xFFFFF0C2), Color(0xFFB45309))
        ShiftType.NIGHT_SPECIAL -> if (dark) ShiftTone(Color(0xFF3D2113), Color(0xFFF0A172)) else ShiftTone(Color(0xFFFDE7C7), Color(0xFF9A3412))
        ShiftType.LEAVE -> if (dark) ShiftTone(Color(0xFF262B31), Color(0xFFB6BFC9)) else ShiftTone(Color(0xFFE5E7EB), Color(0xFF475467))
    }
}

/** 深青底上的班次色点 / 节奏条色（Web --shift-*-on-dark）。 */
fun plaqueShiftDot(shift: ShiftType): Color = when (shift) {
    ShiftType.DAY -> Color(0xFF7CC7EA)
    ShiftType.NIGHT -> Color(0xFF7E9FE0)
    ShiftType.REST -> Color(0xFF6FAE8A)
    ShiftType.DAY_SPECIAL -> Color(0xFFFFD27A)
    ShiftType.NIGHT_SPECIAL -> Color(0xFFF0A56A)
    ShiftType.LEAVE -> Color(0xFF9AA6B0)
}

/** 待办便笺六色底（Web --todo-tone-*-bg）。 */
@Composable
fun todoToneBg(tone: Int): Color {
    val dark = AppTheme.colors == DarkColors
    return if (!dark) {
        when (tone) {
            1 -> Color(0xFFFFF3CF)
            2 -> Color(0xFFFFE4E6)
            3 -> Color(0xFFE3F2FD)
            4 -> Color(0xFFE6F7EC)
            5 -> Color(0xFFF1EAFF)
            else -> Color(0xFFFFE8D6)
        }
    } else {
        when (tone) {
            1 -> Color(0xFF33290F)
            2 -> Color(0xFF351A1F)
            3 -> Color(0xFF10293C)
            4 -> Color(0xFF123526)
            5 -> Color(0xFF261A3A)
            else -> Color(0xFF351F13)
        }
    }
}

/** 待办便笺六色墨（Web --todo-tone-*-ink）。 */
@Composable
fun todoToneInk(tone: Int): Color {
    val dark = AppTheme.colors == DarkColors
    return if (!dark) {
        when (tone) {
            1 -> Color(0xFF7A4B00)
            2 -> Color(0xFF9F1239)
            3 -> Color(0xFF0B5A8A)
            4 -> Color(0xFF166534)
            5 -> Color(0xFF5B21B6)
            else -> Color(0xFF9A3412)
        }
    } else {
        when (tone) {
            1 -> Color(0xFFE8C37A)
            2 -> Color(0xFFF0A3B1)
            3 -> Color(0xFF8EC6EA)
            4 -> Color(0xFF86D9A8)
            5 -> Color(0xFFC1A8EE)
            else -> Color(0xFFEFA87C)
        }
    }
}

/** 法定角标（Web --warning-bg / --warning-ink）。 */
@Composable
fun legalBadgeTone(): ShiftTone {
    val c = AppTheme.colors
    return ShiftTone(bg = c.warningContainer, ink = c.onWarningContainer)
}

/** 加班相关强调文字。 */
@Composable
fun overtimeInk(): Color = AppTheme.colors.otInk

/** 加班小时胶囊（Web .cal-ot）。 */
@Composable
fun overtimeBadgeTone(): ShiftTone {
    val c = AppTheme.colors
    return ShiftTone(bg = c.otBg, ink = c.otInk)
}

/**
 * 加班费分档胶囊：1 低 / 2 中 / 3 高（阈值由 `StatsCalculator.payTier` 判定）。
 * 每日明细行尾的金额胶囊用。
 */
@Composable
fun payTierTone(tier: Int): ShiftTone {
    val c = AppTheme.colors
    return when (tier) {
        3 -> ShiftTone(bg = c.tierHighBg, ink = c.tierHighInk)
        2 -> ShiftTone(bg = c.tierMidBg, ink = c.tierMidInk)
        else -> ShiftTone(bg = c.tierLowBg, ink = c.tierLowInk)
    }
}
