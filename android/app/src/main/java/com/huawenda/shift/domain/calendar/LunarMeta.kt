package com.huawenda.shift.domain.calendar

import java.time.LocalDate
import java.util.Base64

/**
 * 日历格子 / 值班牌上的农历副标签（对齐 Web 端 `calendarMeta.ts`）：
 * 节日 > 节气 > 农历日；「初一」在格子里换成月份名。
 */
data class CalendarMeta(
    /** 格子里的短标签：节日 / 节气 / 农历日（初一为月份名） */
    val label: String,
    /** 带月份的完整农历（如「冬月十三」「闰六月初一」） */
    val lunarLabel: String,
    val isFestival: Boolean,
)

/**
 * 农历、节气与节日换算（纯 Kotlin，数据表见 [LunarData]）。
 * 支持范围：1900-01-31 至 2100-12-31；超出范围返回空标签，不抛异常。
 */
object LunarMeta {
    private const val MAX_LABEL_LENGTH = 3
    val EMPTY = CalendarMeta("", "", false)

    private val DAY_NAMES = arrayOf(
        "初一", "初二", "初三", "初四", "初五", "初六", "初七", "初八", "初九", "初十",
        "十一", "十二", "十三", "十四", "十五", "十六", "十七", "十八", "十九", "二十",
        "廿一", "廿二", "廿三", "廿四", "廿五", "廿六", "廿七", "廿八", "廿九", "三十",
    )

    private val MONTH_NAMES = arrayOf("正", "二", "三", "四", "五", "六", "七", "八", "九", "十", "冬", "腊")

    /** 节气名按 [LunarData.JIEQI_B64] 的排列顺序 */
    private val TERM_NAMES = arrayOf(
        "小寒", "大寒", "立春", "雨水", "惊蛰", "春分", "清明", "谷雨",
        "立夏", "小满", "芒种", "夏至", "小暑", "大暑", "立秋", "处暑",
        "白露", "秋分", "寒露", "霜降", "立冬", "小雪", "大雪", "冬至",
    )

    private val SOLAR_FESTIVALS = mapOf(
        "1-1" to "元旦节",
        "2-14" to "情人节",
        "3-8" to "妇女节",
        "3-12" to "植树节",
        "3-15" to "消费者权益日",
        "4-1" to "愚人节",
        "5-1" to "劳动节",
        "5-4" to "青年节",
        "6-1" to "儿童节",
        "7-1" to "建党节",
        "8-1" to "建军节",
        "9-10" to "教师节",
        "10-1" to "国庆节",
        "10-31" to "万圣节前夜",
        "11-1" to "万圣节",
        "12-24" to "平安夜",
        "12-25" to "圣诞节",
    )

    /** 按「月-第几周-周几（周日=0）」或「月-0-周几（当月最后一周）」匹配 */
    private val WEEK_FESTIVALS = mapOf(
        "3-0-1" to "全国中小学生安全教育日",
        "5-2-0" to "母亲节",
        "5-3-0" to "全国助残日",
        "6-3-0" to "父亲节",
        "9-3-6" to "全民国防教育日",
        "10-1-1" to "世界住房日",
        "11-4-4" to "感恩节",
    )

    private val LUNAR_FESTIVALS = mapOf(
        "1-1" to "春节",
        "1-15" to "元宵节",
        "2-2" to "龙头节",
        "5-5" to "端午节",
        "7-7" to "七夕节",
        "8-15" to "中秋节",
        "9-9" to "重阳节",
        "12-8" to "腊八节",
    )

    private val jieQiBytes: ByteArray by lazy { Base64.getDecoder().decode(LunarData.JIEQI_B64) }

    /** 入口：传入 `yyyy-MM-dd`，非法或超出范围返回 [EMPTY]。 */
    fun getCalendarMeta(dateKey: String): CalendarMeta {
        return try {
            metaFor(LocalDate.parse(dateKey))
        } catch (e: Exception) {
            EMPTY
        }
    }

    fun getCalendarMeta(date: LocalDate): CalendarMeta = try {
        metaFor(date)
    } catch (e: Exception) {
        EMPTY
    }

    private fun metaFor(date: LocalDate): CalendarMeta {
        val lunar = solarToLunar(date) ?: return EMPTY
        val dayName = DAY_NAMES.getOrNull(lunar.day - 1) ?: return EMPTY
        val monthStem = MONTH_NAMES.getOrNull(lunar.month - 1) ?: return EMPTY
        val lunarMonth = (if (lunar.isLeap) "闰" else "") + monthStem + "月"
        val lunarLabel = lunarMonth + dayName

        val festival = (solarFestivals(date) + lunarFestivals(lunar))
            .firstOrNull { it.length <= MAX_LABEL_LENGTH }
        if (festival != null) {
            return CalendarMeta(formatFestival(festival), lunarLabel, true)
        }

        val jieQi = jieQiOf(date)
        if (jieQi != null) {
            return CalendarMeta(jieQi, lunarLabel, true)
        }

        val label = if (dayName == "初一") lunarMonth else dayName
        return CalendarMeta(label, lunarLabel, false)
    }

    private data class LunarDate(val year: Int, val month: Int, val day: Int, val isLeap: Boolean)

    private fun solarToLunar(date: LocalDate): LunarDate? {
        if (date.year > LunarData.LAST_YEAR) return null
        val epoch = date.toEpochDay() - LunarData.BASE_EPOCH_DAY
        if (epoch < 0) return null

        val starts = LunarData.YEAR_START
        var lo = 0
        var hi = starts.size - 1
        var idx = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (starts[mid] <= epoch) {
                idx = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        if (idx < 0) return null

        var offset = (epoch - starts[idx]).toInt()
        val info = LunarData.YEAR_INFO[idx]
        val leap = (info ushr 13) and 0xF
        val monthCount = if (leap == 0) 12 else 13
        for (i in 0 until monthCount) {
            val len = if ((info ushr i) and 1 == 1) 30 else 29
            if (offset < len) {
                val month: Int
                val isLeap: Boolean
                when {
                    leap != 0 && i == leap -> {
                        month = leap
                        isLeap = true
                    }
                    leap != 0 && i > leap -> {
                        month = i
                        isLeap = false
                    }
                    else -> {
                        month = i + 1
                        isLeap = false
                    }
                }
                return LunarDate(LunarData.FIRST_YEAR + idx, month, offset + 1, isLeap)
            }
            offset -= len
        }
        return null
    }

    /** 农历某年最后一个农历月（腊月）的天数，用于判断除夕。 */
    private fun lastMonthLength(lunarYear: Int): Int {
        val idx = lunarYear - LunarData.FIRST_YEAR
        if (idx !in LunarData.YEAR_INFO.indices) return 0
        val info = LunarData.YEAR_INFO[idx]
        val leap = (info ushr 13) and 0xF
        val monthIndex = if (leap == 0) 11 else 12
        return if ((info ushr monthIndex) and 1 == 1) 30 else 29
    }

    private fun solarFestivals(date: LocalDate): List<String> {
        val result = ArrayList<String>(2)
        SOLAR_FESTIVALS["${date.monthValue}-${date.dayOfMonth}"]?.let { result.add(it) }
        val week = (date.dayOfMonth + 6) / 7
        // LocalDate.dayOfWeek：周一=1 … 周日=7；换算成 JS 的周日=0
        val weekday = date.dayOfWeek.value % 7
        WEEK_FESTIVALS["${date.monthValue}-$week-$weekday"]?.let { result.add(it) }
        if (date.dayOfMonth + 7 > date.lengthOfMonth()) {
            WEEK_FESTIVALS["${date.monthValue}-0-$weekday"]?.let { result.add(it) }
        }
        return result
    }

    private fun lunarFestivals(lunar: LunarDate): List<String> {
        val result = ArrayList<String>(2)
        if (!lunar.isLeap) {
            LUNAR_FESTIVALS["${lunar.month}-${lunar.day}"]?.let { result.add(it) }
        }
        if (!lunar.isLeap && lunar.month == 12 && lunar.day == lastMonthLength(lunar.year)) {
            result.add("除夕")
        }
        return result
    }

    /** 与 Web 一致：三字节日名去掉末尾「节」（端午节 → 端午，春节保持两字）。 */
    private fun formatFestival(festival: String): String =
        if (festival.length == 3 && festival.endsWith("节")) festival.substring(0, festival.length - 1) else festival

    private fun jieQiOf(date: LocalDate): String? {
        val yi = date.year - LunarData.FIRST_YEAR
        if (yi !in 0..(LunarData.LAST_YEAR - LunarData.FIRST_YEAR)) return null
        val term = (date.monthValue - 1) * 2 + if (date.dayOfMonth <= 15) 0 else 1
        val idx = yi * TERM_NAMES.size + term
        if (idx !in jieQiBytes.indices) return null
        return if (jieQiBytes[idx].toInt() == date.dayOfMonth) TERM_NAMES[term] else null
    }
}
