package com.huawenda.shift.domain.rules

enum class LeaveDuration(val value: String, val hours: Int) {
    HALF("4h", 4),
    FULL("8h", 8);

    companion object {
        val DEFAULT = FULL
        fun fromValue(value: Any?): LeaveDuration? = when (value) {
            "4h", HALF -> HALF
            "8h", FULL -> FULL
            else -> null
        }
    }
}

object LeaveRules {
    fun leaveHoursOf(duration: LeaveDuration?): Int = (duration ?: LeaveDuration.DEFAULT).hours

    /** 只有事假才带时长；其余一律清掉；事假缺省按一天 */
    fun sanitizeLeave(shift: String, duration: Any?): LeaveDuration? {
        if (shift != "事假") return null
        return LeaveDuration.fromValue(duration) ?: LeaveDuration.DEFAULT
    }

    fun formatLeaveDuration(duration: LeaveDuration?): String = (duration ?: LeaveDuration.DEFAULT).value
}
