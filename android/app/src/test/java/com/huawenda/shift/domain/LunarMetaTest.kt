package com.huawenda.shift.domain

import com.huawenda.shift.domain.calendar.LunarMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LunarMetaTest {

    private data class Row(val date: String, val label: String, val lunarLabel: String, val festival: Boolean)

    private fun loadFixture(): List<Row> {
        val stream = javaClass.classLoader.getResourceAsStream("fixtures/lunar-meta-2025-2036.txt")
            ?: error("缺少对拍夹具 fixtures/lunar-meta-2025-2036.txt")
        return stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.filter { it.isNotBlank() }.map { line ->
                val parts = line.split("|")
                Row(parts[0], parts[1], parts[2], parts[3] == "1")
            }.toList()
        }
    }

    @Test
    fun `逐日对拍 Web 端 2025-2036 农历标签`() {
        val rows = loadFixture()
        assertEquals(4383, rows.size)
        var mismatch = 0
        val details = StringBuilder()
        for (row in rows) {
            val meta = LunarMeta.getCalendarMeta(row.date)
            if (meta.label != row.label || meta.lunarLabel != row.lunarLabel || meta.isFestival != row.festival) {
                mismatch++
                if (details.length < 600) {
                    details.append("${row.date}: 期望(${row.label}, ${row.lunarLabel}, ${row.festival}) 实际(${meta.label}, ${meta.lunarLabel}, ${meta.isFestival})\n")
                }
            }
        }
        assertEquals("农历对拍不一致：\n$details", 0, mismatch)
    }

    @Test
    fun `典型日期文案`() {
        // 普通农历日
        LunarMeta.getCalendarMeta("2026-12-21").let {
            assertEquals("十三", it.label)
            assertEquals("冬月十三", it.lunarLabel)
            assertFalse(it.isFestival)
        }
        // 春节：两字节日不去「节」
        LunarMeta.getCalendarMeta("2026-02-17").let {
            assertEquals("春节", it.label)
            assertEquals("正月初一", it.lunarLabel)
            assertTrue(it.isFestival)
        }
        // 除夕
        LunarMeta.getCalendarMeta("2026-02-16").let {
            assertEquals("除夕", it.label)
            assertEquals("腊月廿九", it.lunarLabel)
            assertTrue(it.isFestival)
        }
        // 节气
        LunarMeta.getCalendarMeta("2026-04-05").let {
            assertEquals("清明", it.label)
            assertEquals("二月十八", it.lunarLabel)
            assertTrue(it.isFestival)
        }
        // 闰月：初一在格子里显示月份名
        LunarMeta.getCalendarMeta("2025-07-25").let {
            assertEquals("闰六月", it.label)
            assertEquals("闰六月初一", it.lunarLabel)
            assertFalse(it.isFestival)
        }
        // 三字节日去「节」
        LunarMeta.getCalendarMeta("2026-06-19").let {
            assertEquals("端午", it.label)
            assertEquals("五月初五", it.lunarLabel)
            assertTrue(it.isFestival)
        }
        // 阳历三字节日去「节」
        LunarMeta.getCalendarMeta("2026-01-01").let {
            assertEquals("元旦", it.label)
            assertTrue(it.isFestival)
        }
        // 按周的节日：母亲节、父亲节、感恩节
        assertEquals("母亲", LunarMeta.getCalendarMeta("2026-05-10").label)
        assertEquals("父亲", LunarMeta.getCalendarMeta("2026-06-21").label)
        assertEquals("感恩", LunarMeta.getCalendarMeta("2026-11-26").label)
    }

    @Test
    fun `非法或超范围日期返回空标签`() {
        assertEquals(LunarMeta.EMPTY, LunarMeta.getCalendarMeta("not-a-date"))
        assertEquals(LunarMeta.EMPTY, LunarMeta.getCalendarMeta("2026-02-30"))
        assertEquals(LunarMeta.EMPTY, LunarMeta.getCalendarMeta("1899-12-31"))
        assertEquals(LunarMeta.EMPTY, LunarMeta.getCalendarMeta("2101-01-01"))
        // 支持范围两端都有结果
        assertTrue(LunarMeta.getCalendarMeta("1900-01-31").lunarLabel.isNotEmpty())
        assertTrue(LunarMeta.getCalendarMeta("2100-12-31").lunarLabel.isNotEmpty())
    }
}
