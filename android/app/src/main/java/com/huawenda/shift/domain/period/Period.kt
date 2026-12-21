package com.huawenda.shift.domain.period

import com.huawenda.shift.domain.date.DateUtils
import java.time.LocalDate

/** 结算月：上月 20 日 ~ 本月 19 日。 */
data class MonthKey(val year: Int, val month: Int)

data class Period(
    val key: String,
    val year: Int,
    val month: Int,
    val startDate: String,
    val endDate: String,
    val dates: List<String>,
)

data class CalendarCell(
    val key: String,
    val date: String,
    val inPeriod: Boolean,
)

object Periods {
    fun isMonthKey(year: Int, month: Int): Boolean = year in 1970..2200 && month in 1..12

    fun monthKeyToString(key: MonthKey): String = "${key.year}-${key.month.toString().padStart(2, '0')}"

    private val MONTH_RE = Regex("^(\\d{4})-(\\d{1,2})$")

    fun parseMonthKey(text: String): MonthKey? {
        val match = MONTH_RE.matchEntire(text.trim()) ?: return null
        val year = match.groupValues[1].toInt()
        val month = match.groupValues[2].toInt()
        return if (isMonthKey(year, month)) MonthKey(year, month) else null
    }

    fun getPeriod(key: MonthKey): Period {
        // 上月 20 日（month 是 1-12，减 1 得 0 基的前一月，LocalDate 会自动跨年）
        val start = LocalDate.of(key.year, key.month, 1).minusMonths(1).withDayOfMonth(20)
        val end = LocalDate.of(key.year, key.month, 1).withDayOfMonth(19)
        val dates = ArrayList<String>()
        var cursor = start
        while (!cursor.isAfter(end)) {
            dates.add(DateUtils.formatDateKey(cursor))
            cursor = cursor.plusDays(1)
        }
        return Period(monthKeyToString(key), key.year, key.month, DateUtils.formatDateKey(start), DateUtils.formatDateKey(end), dates)
    }

    fun shiftMonth(key: MonthKey, delta: Int): MonthKey {
        val index = key.year * 12 + (key.month - 1) + delta
        val year = Math.floorDiv(index, 12)
        val month = Math.floorMod(index, 12) + 1
        return MonthKey(year, month)
    }

    fun compareMonth(a: MonthKey, b: MonthKey): Int = a.year * 12 + a.month - (b.year * 12 + b.month)

    /** 20 日及以后算下个月 */
    fun currentMonthKey(now: LocalDate = LocalDate.now()): MonthKey {
        val month = now.monthValue
        return if (now.dayOfMonth >= 20) {
            if (month == 12) MonthKey(now.year + 1, 1) else MonthKey(now.year, month + 1)
        } else MonthKey(now.year, month)
    }

    fun formatMonthTitle(key: MonthKey): String = "${key.year} 年 ${key.month} 月"

    fun formatPeriodRange(period: Period): String {
        val start = DateUtils.parseDateKey(period.startDate)
        val end = DateUtils.parseDateKey(period.endDate)
        return "${start.monthValue}月${start.dayOfMonth}日 - ${end.monthValue}月${end.dayOfMonth}日"
    }

    fun buildCalendarGrid(period: Period): List<CalendarCell> {
        val cells = ArrayList<CalendarCell>()
        val leading = DateUtils.weekdayIndex(period.startDate)
        val start = DateUtils.parseDateKey(period.startDate)
        for (back in leading downTo 1) {
            val date = DateUtils.formatDateKey(start.minusDays(back.toLong()))
            cells.add(CalendarCell("lead-$back", date, false))
        }
        period.dates.forEach { cells.add(CalendarCell(it, it, true)) }
        var ahead = 1
        val end = DateUtils.parseDateKey(period.endDate)
        while (cells.size % 7 != 0) {
            val date = DateUtils.formatDateKey(end.plusDays(ahead.toLong()))
            cells.add(CalendarCell("tail-$ahead", date, false))
            ahead += 1
        }
        return cells
    }
}
