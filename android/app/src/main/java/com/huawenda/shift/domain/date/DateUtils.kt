package com.huawenda.shift.domain.date

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object DateUtils {
    private val KEY_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    val WEEKDAY_LABELS = listOf("日", "一", "二", "三", "四", "五", "六")

    fun parseDateKey(key: String): LocalDate {
        val parts = key.split("-")
        return LocalDate.of(parts[0].toInt(), parts[1].toInt(), parts[2].toInt())
    }

    fun formatDateKey(date: LocalDate): String = date.format(KEY_FORMAT)

    fun addDays(date: LocalDate, days: Long): LocalDate = date.plusDays(days)

    fun daysBetween(a: String, b: String): Long = ChronoUnit.DAYS.between(parseDateKey(a), parseDateKey(b))

    /** '2026-10-20' -> '10/20' */
    fun formatMonthDay(key: String): String = key.substring(5, 7) + "/" + key.substring(8, 10)

    /** '2026-10-20' -> '20' */
    fun formatDayNumber(key: String): String = key.substring(8, 10)

    /** '2026-11-20' -> '2026年11月20日' */
    fun formatChineseDate(key: String): String {
        val p = key.split("-")
        return "${p[0].toInt()}年${p[1].toInt()}月${p[2].toInt()}日"
    }

    /** 0 = 周日，与 JS getDay() 对齐 */
    fun weekdayIndex(key: String): Int = when (parseDateKey(key).dayOfWeek) {
        DayOfWeek.SUNDAY -> 0
        DayOfWeek.MONDAY -> 1
        DayOfWeek.TUESDAY -> 2
        DayOfWeek.WEDNESDAY -> 3
        DayOfWeek.THURSDAY -> 4
        DayOfWeek.FRIDAY -> 5
        DayOfWeek.SATURDAY -> 6
    }

    fun weekdayLabel(key: String): String = WEEKDAY_LABELS[weekdayIndex(key)]

    fun isWeekend(key: String): Boolean {
        val day = weekdayIndex(key)
        return day == 0 || day == 6
    }

    fun todayKey(now: LocalDate = LocalDate.now()): String = formatDateKey(now)

    fun positiveModulo(value: Long, modulo: Int): Int = (((value % modulo) + modulo) % modulo).toInt()
}
