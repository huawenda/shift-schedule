package com.huawenda.shift.ui.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huawenda.shift.domain.calendar.CalendarMeta
import com.huawenda.shift.domain.calendar.LunarMeta
import com.huawenda.shift.domain.date.DateUtils
import com.huawenda.shift.domain.model.DayOverride
import com.huawenda.shift.domain.model.Member
import com.huawenda.shift.domain.model.Roster
import com.huawenda.shift.domain.model.ShiftType
import com.huawenda.shift.domain.model.overrideKey
import com.huawenda.shift.domain.period.CalendarCell
import com.huawenda.shift.domain.period.Period
import com.huawenda.shift.domain.period.Periods
import com.huawenda.shift.domain.roster.RosterQueries
import com.huawenda.shift.domain.rules.LeaveDuration
import com.huawenda.shift.domain.rules.OvertimeRules
import com.huawenda.shift.ui.components.AppShiftPill
import com.huawenda.shift.ui.theme.AppDimens
import com.huawenda.shift.ui.theme.AppTheme
import com.huawenda.shift.ui.theme.legalBadgeTone
import com.huawenda.shift.ui.theme.overtimeBadgeTone
import java.time.LocalDateTime

@Composable
internal fun MonthCalendar(
    roster: Roster,
    self: Member,
    period: Period,
    now: LocalDateTime,
    onDayClick: (String) -> Unit,
) {
    val c = AppTheme.colors
    val grid = remember(period) { Periods.buildCalendarGrid(period) }
    val metas = remember(grid) { grid.associate { it.date to LunarMeta.getCalendarMeta(it.date) } }
    val recordMap = remember(roster) { RosterQueries.getRecordMap(roster) }
    val overrideMap = remember(roster) { RosterQueries.getOverrideMap(roster) }
    val todoDates = remember(roster) { roster.todos.filter { !it.done }.map { it.date }.toSet() }
    val todayKey = DateUtils.formatDateKey(now.toLocalDate())

    Column(Modifier.fillMaxWidth().padding(horizontal = AppDimens.pageMargin)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
            DateUtils.WEEKDAY_LABELS.forEach { w ->
                Text(
                    w,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Column(
            modifier = Modifier.padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            grid.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    week.forEach { cell ->
                        CalendarDayCell(
                            cell = cell,
                            meta = metas[cell.date] ?: LunarMeta.EMPTY,
                            shift = RosterQueries.getEffectiveShift(roster, self, cell.date, overrideMap),
                            record = recordMap[overrideKey(self.id, cell.date)],
                            hasTodo = cell.date in todoDates,
                            isToday = cell.date == todayKey,
                            modifier = Modifier.weight(1f),
                            onClick = { if (cell.inPeriod) onDayClick(cell.date) },
                        )
                    }
                    repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
internal fun CalendarDayCell(
    cell: CalendarCell,
    meta: CalendarMeta,
    shift: ShiftType?,
    record: DayOverride?,
    hasTodo: Boolean,
    isToday: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(AppDimens.controlRadius)
    val borderColor = when {
        !cell.inPeriod -> Color.Transparent
        isToday -> c.brand
        else -> c.divider
    }
    val legalTone = legalBadgeTone()
    val otTone = overtimeBadgeTone()
    val day = DateUtils.formatDayNumber(cell.date)

    // 固定槽位布局：日期 22 + 2 + 农历 12 + 2 + 加班 12 + 2 + 班次 18 = 70，加 3dp×2 内边距 = 76dp。
    // 任一元素不存在时保留空槽位，所有元素位置不随内容变化。
    Column(
        modifier = modifier
            .height(76.dp)
            .clip(shape)
            .background(if (cell.inPeriod) c.surface else c.surfaceContainer)
            .border(if (isToday) 1.5.dp else 0.5.dp, borderColor, shape)
            .clickable(enabled = cell.inPeriod, onClick = onClick)
            .padding(3.dp),
    ) {
        val hasLegal = record?.isLegal == true
        val overtimeHours = record?.overtimeHours ?: 0.0
        val halfLeave = record?.shift == ShiftType.LEAVE && record.leaveDuration == LeaveDuration.HALF

        // 槽位 1：日期 + 待办短横 + 右上角法定角标（固定 22dp）
        Row(
            modifier = Modifier.fillMaxWidth().height(22.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // 日期 + 待办短横：短横画在文字自身正下方，宽度严格等于日期文字宽度
            Box(Modifier.weight(1f)) {
                Text(
                    day,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                    color = if (cell.inPeriod) c.textPrimary else c.textTertiary,
                    modifier = Modifier
                        // 底部预留 2dp 间距 + 2dp 短横高度，有无待办的格子日期行一样高
                        .padding(bottom = 4.dp)
                        .drawBehind {
                            if (hasTodo && cell.inPeriod) {
                                val gap = 2.dp.toPx()
                                val stroke = 2.dp.toPx()
                                drawRect(
                                    color = c.todoInk,
                                    topLeft = Offset(0f, size.height + gap),
                                    size = Size(size.width, stroke),
                                )
                            }
                        },
                )
            }
            // 法定角标挂右上角（对齐 Web 移动端 .cal-corner > .cal-legal 绝对定位）
            if (hasLegal) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(AppDimens.subRadius))
                        .background(legalTone.bg)
                        .border(0.5.dp, c.warningSolid, RoundedCornerShape(AppDimens.subRadius))
                        .padding(horizontal = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "法",
                        color = legalTone.ink,
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        // 槽位 2：农历 / 节日 / 节气（固定 12dp，空则占位）
        Box(
            modifier = Modifier.fillMaxWidth().height(12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (meta.label.isNotEmpty()) {
                Text(
                    meta.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 11.sp),
                    color = when {
                        !cell.inPeriod -> c.textTertiary
                        meta.isFestival -> c.warning
                        else -> c.textSecondary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        // 槽位 3：加班数 / 4h 事假（固定 12dp，空则占位）
        Box(
            modifier = Modifier.fillMaxWidth().height(12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (overtimeHours > 0 || halfLeave) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (overtimeHours > 0) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(AppDimens.markRadius))
                                .background(otTone.bg)
                                .padding(horizontal = 2.dp),
                        ) {
                            Text(
                                "+${OvertimeRules.formatOvertimeHours(overtimeHours)}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = otTone.ink,
                                maxLines = 1,
                            )
                        }
                    }
                    if (halfLeave) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(AppDimens.subRadius))
                                .background(c.surfaceVariant)
                                .padding(horizontal = 2.dp),
                        ) {
                            Text(
                                "4h",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = c.textSecondary,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        // 槽位 4：班次色块（固定 18dp，空则占位）
        Box(
            modifier = Modifier.fillMaxWidth().height(18.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (shift != null) {
                AppShiftPill(
                    shift = shift,
                    modifier = Modifier.fillMaxWidth().alpha(if (cell.inPeriod) 1f else 0.6f),
                )
            }
        }
    }
}

// ───────────────────────────── 待办 ─────────────────────────────
