package com.huawenda.shift.domain.shift

import com.huawenda.shift.domain.date.DateUtils
import com.huawenda.shift.domain.model.Member
import com.huawenda.shift.domain.model.Roster
import com.huawenda.shift.domain.model.ShiftType
import com.huawenda.shift.domain.roster.RosterQueries
import java.time.LocalDate
import java.time.LocalDateTime

data class ShiftWindow(
    val date: String,
    val shift: ShiftType,
    val start: LocalDateTime,
    val end: LocalDateTime,
)

/** 当前 / 下一班计算：夜班跨零点（20:00 → 次日 08:00）仍算同一天的班 */
object CurrentShift {

    fun effectiveShift(roster: Roster, member: Member, date: String): ShiftType? {
        val record = RosterQueries.getDayRecord(roster, member.id, date)
        return record?.shift ?: RosterQueries.getTemplateShift(roster, member, date)
    }

    fun windowOf(shift: ShiftType, dateKey: String): ShiftWindow? {
        val day = DateUtils.parseDateKey(dateKey)
        return when (shift) {
            ShiftType.DAY, ShiftType.DAY_SPECIAL -> ShiftWindow(dateKey, shift, day.atTime(8, 0), day.atTime(20, 0))
            ShiftType.NIGHT, ShiftType.NIGHT_SPECIAL -> ShiftWindow(dateKey, shift, day.atTime(20, 0), day.plusDays(1).atTime(8, 0))
            else -> null
        }
    }

    /** 正在进行中的班（含跨零点的夜班）；没有则为 null */
    fun currentWindow(roster: Roster, member: Member, now: LocalDateTime): ShiftWindow? {
        val today = now.toLocalDate()
        for (offset in longArrayOf(-1, 0)) {
            val date = DateUtils.formatDateKey(today.plusDays(offset))
            val shift = effectiveShift(roster, member, date) ?: continue
            val window = windowOf(shift, date) ?: continue
            if (!now.isBefore(window.start) && now.isBefore(window.end)) return window
        }
        return null
    }

    /** 下一个即将开始的班（严格晚于 now）；30 天内找不到返回 null */
    fun nextWindow(roster: Roster, member: Member, now: LocalDateTime): ShiftWindow? {
        val today = now.toLocalDate()
        for (offset in -1L..30L) {
            val date = DateUtils.formatDateKey(today.plusDays(offset))
            val shift = effectiveShift(roster, member, date) ?: continue
            val window = windowOf(shift, date) ?: continue
            if (window.start.isAfter(now)) return window
        }
        return null
    }
}
