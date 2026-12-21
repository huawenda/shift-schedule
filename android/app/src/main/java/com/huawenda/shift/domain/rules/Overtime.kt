package com.huawenda.shift.domain.rules

import com.huawenda.shift.domain.model.ShiftType
import kotlin.math.floor
import kotlin.math.min

const val MAX_OVERTIME_HOURS = 24
const val OVERTIME_STEP = 0.5

object OvertimeRules {
    fun canRecordOvertime(shift: ShiftType): Boolean = shift.isWork

    fun canMarkLegal(shift: ShiftType): Boolean = shift.isWork || shift == ShiftType.REST

    fun getOvertimePresets(shift: ShiftType, isLegal: Boolean): List<Double> {
        if (!canRecordOvertime(shift)) return emptyList()
        return if (isLegal || shift == ShiftType.DAY_SPECIAL || shift == ShiftType.NIGHT_SPECIAL) {
            listOf(10.0, 11.0, 11.5)
        } else {
            listOf(2.0, 3.0, 3.5)
        }
    }

    /** 非法/负数 -> 0；向下取到 0.5 的整数倍；封顶 24 */
    fun normalizeOvertimeHours(value: Any?): Double {
        val parsed = when (value) {
            is Number -> value.toDouble()
            is String -> value.trim().toDoubleOrNull() ?: Double.NaN
            else -> Double.NaN
        }
        if (!parsed.isFinite() || parsed <= 0) return 0.0
        val snapped = floor(parsed * 2) / 2
        return min(snapped, MAX_OVERTIME_HOURS.toDouble())
    }

    fun formatOvertimeHours(hours: Double): String {
        val isInt = hours == floor(hours)
        return if (isInt) "${hours.toInt()}h" else String.format(java.util.Locale.US, "%.1fh", hours)
    }

    data class Sanitized(val overtimeHours: Double?, val isLegal: Boolean?)

    fun sanitizeOvertime(shift: ShiftType, hours: Double? = null, isLegal: Boolean? = null): Sanitized {
        val normalized = if (canRecordOvertime(shift)) normalizeOvertimeHours(hours ?: 0.0) else 0.0
        val legal = if (canMarkLegal(shift) && isLegal == true) true else null
        return Sanitized(
            overtimeHours = if (normalized > 0) normalized else null,
            isLegal = legal,
        )
    }
}
