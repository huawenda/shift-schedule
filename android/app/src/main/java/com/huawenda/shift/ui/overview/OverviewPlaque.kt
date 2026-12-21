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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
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
import com.huawenda.shift.ui.theme.AppDimens
import com.huawenda.shift.ui.theme.AppTheme
import com.huawenda.shift.ui.theme.plaqueShiftDot
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
internal fun ValuePlaque(roster: Roster, self: Member, period: Period, now: LocalDateTime) {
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
                    // 标题行：下一班（左）+ 今天日期（右）
                    val todayLine = buildAnnotatedString {
                        withStyle(SpanStyle(color = c.plaqueMuted)) { append("今天 ") }
                        withStyle(SpanStyle(color = c.plaqueText, fontWeight = FontWeight.Bold)) {
                            append("${today.monthValue}/${today.dayOfMonth} 周${DateUtils.weekdayLabel(todayKey)}")
                        }
                        if (todayMeta.isNotBlank()) {
                            withStyle(SpanStyle(color = c.plaqueMuted)) { append(" · $todayMeta") }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (current != null) "正在进行" else "下一班",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold),
                            color = c.plaqueMuted,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            todayLine,
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f),
                        )
                    }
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
                            "${working.start.format(HM)} – ${working.end.format(HM)}"
                        } else {
                            "${working.date.takeLast(5).replace('-', '/')} · ${working.start.format(HM)} 开始"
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

internal val HM = DateTimeFormatter.ofPattern("HH:mm")

internal fun fmtDays(v: Double): String = if (v == Math.floor(v)) v.toInt().toString() else v.toString()

// ───────────────────────────── 日历 ─────────────────────────────
