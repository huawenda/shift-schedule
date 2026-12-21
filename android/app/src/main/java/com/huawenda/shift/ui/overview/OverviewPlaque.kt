package com.huawenda.shift.ui.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huawenda.shift.domain.calendar.LunarMeta
import com.huawenda.shift.domain.date.DateUtils
import com.huawenda.shift.domain.model.Member
import com.huawenda.shift.domain.model.Roster
import com.huawenda.shift.domain.model.ShiftType
import com.huawenda.shift.domain.period.Period
import com.huawenda.shift.domain.roster.RosterQueries
import com.huawenda.shift.domain.shift.CurrentShift
import com.huawenda.shift.domain.stats.MonthStats
import com.huawenda.shift.ui.theme.AppDimens
import com.huawenda.shift.ui.theme.AppTheme
import com.huawenda.shift.ui.theme.plaqueShiftDot
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
internal fun ValuePlaque(roster: Roster, self: Member, period: Period, stats: MonthStats?, now: LocalDateTime) {
    val c = AppTheme.colors
    val current = CurrentShift.currentWindow(roster, self, now)
    val next = CurrentShift.nextWindow(roster, self, now)
    val working = current ?: next
    val overrideMap = remember(roster) { RosterQueries.getOverrideMap(roster) }
    val today = now.toLocalDate()
    val todayKey = DateUtils.formatDateKey(today)
    val todayMeta = remember(todayKey) {
        val meta = LunarMeta.getCalendarMeta(todayKey)
        if (meta.isFestival) meta.label else meta.lunarLabel
    }

    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = AppDimens.pageMargin),
        shape = RoundedCornerShape(AppDimens.panelRadius),
        color = c.plaqueBg,
        contentColor = c.plaqueText,
    ) {
        Column(Modifier.fillMaxWidth()) {
            // 第一行：班次（左）+ 倒计时（右）
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                Column(
                    Modifier
                        .weight(1f)
                        .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
                ) {
                    Text(
                        if (current != null) "正在进行" else "下一班",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold),
                        color = c.plaqueMuted,
                    )
                    Spacer(Modifier.height(4.dp))
                    if (working != null) {
                        Text(
                            working.shift.label,
                            style = MaterialTheme.typography.displayMedium,
                            color = c.plaqueText,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(6.dp))
                        val rangeText = if (current != null) {
                            "${working.start.format(HM)} – ${working.end.format(HM)} · ${working.shift.durationHours()} 小时"
                        } else {
                            "${working.date.takeLast(5).replace('-', '/')} · ${working.start.format(HM)} 开始 · ${working.shift.durationHours()} 小时"
                        }
                        Text(
                            rangeText,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = c.plaqueMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Text("近期没有排班", style = MaterialTheme.typography.titleLarge, color = c.plaqueText)
                    }
                }
                Box(Modifier.width(0.5.dp).fillMaxHeight().background(c.plaqueLine))
                Column(
                    Modifier
                        .weight(1f)
                        .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
                ) {
                    Text(
                        if (current != null) "距下班" else "距上班",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold),
                        color = c.plaqueMuted,
                    )
                    Spacer(Modifier.height(4.dp))
                    if (working != null) {
                        val ref = if (current != null) working.end else working.start
                        val minutes = Duration.between(now, ref).toMinutes().coerceAtLeast(0)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                "${minutes / 60}",
                                style = MaterialTheme.typography.displayMedium.copy(fontSize = 28.sp, lineHeight = 32.sp),
                                color = c.plaqueText,
                            )
                            Text(
                                " 小时 ",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.plaqueMuted,
                                modifier = Modifier.padding(bottom = 5.dp),
                            )
                            Text(
                                "${minutes % 60}",
                                style = MaterialTheme.typography.displayMedium.copy(fontSize = 28.sp, lineHeight = 32.sp),
                                color = c.plaqueText,
                            )
                            Text(
                                " 分",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.plaqueMuted,
                                modifier = Modifier.padding(bottom = 5.dp),
                            )
                        }
                        val totalMinutes = (working.end.toLocalDate().toEpochDay() - working.start.toLocalDate().toEpochDay()) * 1440L +
                            Duration.between(working.start, working.end).toMinutes()
                        val elapsed = totalMinutes - Duration.between(now, working.end).toMinutes()
                        val fraction = if (totalMinutes > 0) (elapsed.toFloat() / totalMinutes).coerceIn(0.04f, 1f) else 0f
                        Spacer(Modifier.height(10.dp))
                        BoxWithConstraints(Modifier.fillMaxWidth().height(2.dp).background(c.plaqueLine)) {
                            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(c.plaqueAccent))
                            Box(
                                Modifier
                                    .offset(x = (maxWidth - 2.dp) * fraction)
                                    .width(2.dp)
                                    .height(8.dp)
                                    .background(c.plaqueAccent),
                            )
                        }
                    } else {
                        Text("—", style = MaterialTheme.typography.titleLarge, color = c.plaqueMuted)
                    }
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = c.plaqueLine)
            // 本月六格
            Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)) {
                Text(
                    "本月",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold),
                    color = c.plaqueMuted,
                )
                Spacer(Modifier.height(8.dp))
                val cells = listOf(
                    Triple("白班", stats?.days?.day, ShiftType.DAY),
                    Triple("夜班", stats?.days?.night, ShiftType.NIGHT),
                    Triple("休息", stats?.days?.rest, ShiftType.REST),
                    Triple("白特", stats?.days?.daySpecial, ShiftType.DAY_SPECIAL),
                    Triple("夜特", stats?.days?.nightSpecial, ShiftType.NIGHT_SPECIAL),
                    Triple("法定", stats?.days?.legal, null as ShiftType?),
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    cells.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { (label, value, shift) ->
                                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier
                                            .size(8.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(
                                                if (shift != null) plaqueShiftDot(shift) else c.warningSolid,
                                            ),
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        fmtDays(value ?: 0.0),
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontSize = 20.sp,
                                            lineHeight = 22.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = c.plaqueText,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(label, style = MaterialTheme.typography.labelSmall, color = c.plaqueMuted, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("今天 ", style = MaterialTheme.typography.labelMedium, color = c.plaqueMuted)
                    Text(
                        "${today.monthValue}/${today.dayOfMonth} 周${DateUtils.weekdayLabel(todayKey)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = c.plaqueText,
                    )
                    if (todayMeta.isNotBlank()) {
                        Text(
                            " · $todayMeta",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.plaqueMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = c.plaqueLine)
            // 整期节奏条
            Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${self.name} ${RosterQueries.patternLabelOf(roster, self)}".trim(),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
                        color = c.plaqueMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${period.startDate.takeLast(5).replace('-', '/')} → ${period.endDate.takeLast(5).replace('-', '/')}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum", letterSpacing = 0.6.sp),
                        color = c.plaqueMuted,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().height(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    var lastBase: ShiftType? = null
                    period.dates.forEach { date ->
                        val base = RosterQueries.getTemplateShift(roster, self, date) ?: ShiftType.REST
                        if (lastBase != null && base != lastBase) {
                            Spacer(Modifier.width(4.dp))
                        }
                        lastBase = base
                        val shift = RosterQueries.getEffectiveShift(roster, self, date, overrideMap)
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (shift != null) plaqueShiftDot(shift) else Color.Transparent)
                                .then(
                                    if (date == todayKey) {
                                        Modifier.border(1.dp, c.plaqueText, RoundedCornerShape(2.dp))
                                    } else {
                                        Modifier
                                    },
                                ),
                        )
                    }
                }
            }
        }
    }
}

internal fun ShiftType.durationHours(): Int = when (this) {
    ShiftType.DAY, ShiftType.NIGHT, ShiftType.DAY_SPECIAL, ShiftType.NIGHT_SPECIAL -> 12
    ShiftType.REST, ShiftType.LEAVE -> 0
}

internal val HM = DateTimeFormatter.ofPattern("HH:mm")

internal fun fmtDays(v: Double): String = if (v == Math.floor(v)) v.toInt().toString() else v.toString()

// ───────────────────────────── 日历 ─────────────────────────────
