package com.huawenda.shift.domain.model

/** 六种班次（固定语义，不提供增删改），与 Web 端 shifts.ts 一一对应。 */
enum class ShiftType(
    val label: String,
    val short: String,
    val tone: String,
    val startHour: Int? = null,
    val hours: Int? = null,
) {
    DAY("白班", "白", "day", 8, 12),
    NIGHT("夜班", "夜", "night", 20, 12),
    REST("休息", "休", "rest"),
    DAY_SPECIAL("白特", "特", "dayx", 8, 12),
    NIGHT_SPECIAL("夜特", "特", "nightx", 20, 12),
    LEAVE("事假", "假", "leave");

    val isWork: Boolean get() = this != REST && this != LEAVE

    companion object {
        val ALL: List<ShiftType> = entries.toList()

        fun fromLabel(value: String?): ShiftType? = entries.firstOrNull { it.label == value }
        fun isValid(value: String?): Boolean = fromLabel(value) != null
    }
}

/** 原生班次只可能是 白班 / 夜班 / 休息 */
fun nativeShiftOf(shift: ShiftType): ShiftType = when (shift) {
    ShiftType.NIGHT, ShiftType.NIGHT_SPECIAL -> ShiftType.NIGHT
    ShiftType.REST -> ShiftType.REST
    else -> ShiftType.DAY
}
