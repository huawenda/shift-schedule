package com.huawenda.shift.ui.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huawenda.shift.domain.date.DateUtils
import com.huawenda.shift.domain.model.ShiftType
import com.huawenda.shift.domain.model.SalaryRules
import com.huawenda.shift.domain.rules.OvertimeRules
import com.huawenda.shift.domain.stats.MonthStats
import com.huawenda.shift.domain.stats.StatsCalculator
import com.huawenda.shift.ui.components.AppCard
import com.huawenda.shift.ui.components.AppDivider
import com.huawenda.shift.ui.theme.AppDimens
import com.huawenda.shift.ui.theme.AppTheme
import com.huawenda.shift.ui.theme.overtimeInk
import com.huawenda.shift.ui.theme.payTierTone
import com.huawenda.shift.ui.theme.shiftTone

@Composable
internal fun StatsSection(stats: MonthStats) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        DayCountsCard(stats)
        OvertimeChartCard(stats)
        SalaryCard(stats)
        DailyDetailCard(stats)
    }
}

@Composable
internal fun StatHeader(title: String, note: String? = null) {
    val c = AppTheme.colors
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = c.textPrimary, modifier = Modifier.weight(1f))
            if (note != null) {
                Text(note, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            }
        }
        Spacer(Modifier.height(8.dp))
        AppDivider()
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
internal fun DayCountsCard(stats: MonthStats) {
    val c = AppTheme.colors
    val cards = listOf(
        Triple("白班", stats.days.day, ShiftType.DAY),
        Triple("夜班", stats.days.night, ShiftType.NIGHT),
        Triple("休息", stats.days.rest, ShiftType.REST),
        Triple("特勤", stats.days.daySpecial + stats.days.nightSpecial, ShiftType.DAY_SPECIAL),
        Triple("事假", stats.days.leave, ShiftType.LEAVE),
        Triple("法定", stats.days.legal, null as ShiftType?),
    )
    Column(Modifier.padding(horizontal = AppDimens.pageMargin)) {
        AppCard {
            StatHeader("本月概览", "共 ${fmtDays(stats.days.day + stats.days.night + stats.days.rest + stats.days.daySpecial + stats.days.nightSpecial + stats.days.leave + stats.days.legal)} 天")
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                cards.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { (label, days, shift) ->
                            val tone = if (shift != null) shiftTone(shift) else com.huawenda.shift.ui.theme.ShiftTone(c.warningSolid, c.onWarningContainer)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(AppDimens.controlRadius))
                                    .background(tone.bg)
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    fmtDays(days),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 20.sp,
                                        lineHeight = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = tone.ink,
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(label, style = MaterialTheme.typography.labelMedium, color = tone.ink, maxLines = 1)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("出勤 ", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = c.textSecondary)
                Text(
                    fmtDays(stats.days.work),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = c.textPrimary,
                )
                Text(" 天", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = c.textSecondary)
                if (stats.leave.days > 0) {
                    Text(" · 事假 ", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = c.textSecondary)
                    Text(
                        fmtDays(stats.leave.days),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = c.textPrimary,
                    )
                    Text(" 天", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = c.textSecondary)
                }
            }
        }
    }
}

@Composable
internal fun OvertimeChartCard(stats: MonthStats) {
    val c = AppTheme.colors
    // 与 Web 同口径：白 / 夜 / 白特 / 夜特 常显，法定有值才出现
    val columns = buildList {
        add(Triple("白班加班", stats.overtimeByGroup["白班"] ?: 0.0, ShiftType.DAY as ShiftType?))
        add(Triple("夜班加班", stats.overtimeByGroup["夜班"] ?: 0.0, ShiftType.NIGHT))
        add(Triple("白特加班", stats.overtimeByGroup["白特"] ?: 0.0, ShiftType.DAY_SPECIAL))
        add(Triple("夜特加班", stats.overtimeByGroup["夜特"] ?: 0.0, ShiftType.NIGHT_SPECIAL))
        val legal = stats.overtimeByGroup["法定"] ?: 0.0
        if (legal > 0) add(Triple("法定加班", legal, null as ShiftType?))
    }
    val max = columns.maxOfOrNull { it.second } ?: 0.0
    Column(Modifier.padding(horizontal = AppDimens.pageMargin)) {
        AppCard {
            StatHeader("加班分布")
            if (stats.overtime.total <= 0.0) {
                Text(
                    "这个月还没有加班记录。",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = c.textSecondary,
                )
            } else {
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(126.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        columns.forEach { (_, hours, shift) ->
                            val ratio = if (max > 0) (hours / max).toFloat() else 0f
                            val barColor = if (shift != null) shiftTone(shift).bg else c.warningSolid
                            Column(
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                            ) {
                                Text(
                                    if (hours > 0) OvertimeRules.formatOvertimeHours(hours) else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textSecondary,
                                )
                                Spacer(Modifier.height(3.dp))
                                if (hours > 0) {
                                    Box(
                                        Modifier
                                            .width(22.dp)
                                            .height((92 * ratio).coerceAtLeast(3f).dp)
                                            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                            .background(barColor),
                                    )
                                } else {
                                    Spacer(Modifier.height(1.dp))
                                }
                            }
                        }
                    }
                    // 横轴（基线）：与卡片框线同款（0.5dp、divider 色），柱子底部直接落在轴上
                    HorizontalDivider(
                        modifier = Modifier.fillMaxWidth(),
                        thickness = 0.5.dp,
                        color = c.divider,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        columns.forEach { (label, _, _) ->
                            Text(
                                label,
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SalaryCard(stats: MonthStats) {
    val c = AppTheme.colors
    val s = stats.salary
    Column(Modifier.padding(horizontal = AppDimens.pageMargin)) {
        AppCard {
            StatHeader("薪资计算", "时薪 ¥${SalaryRules.formatMoney(s.hourlyWage)}")
            if (!s.hasBase) {
                Text(
                    "还没填基本工资，算不出加班费与实发。",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = c.textSecondary,
                )
            } else {
                MoneyGroup("基本项", SalaryRules.formatMoney(s.fixedTotal))
                MoneyRow("基本工资", SalaryRules.formatMoney(s.base))
                MoneyRow("绩效津贴", SalaryRules.formatMoney(s.performance))
                MoneyRow("岗位津贴", SalaryRules.formatMoney(s.position))

                MoneyGroup("加班与津贴", SalaryRules.formatMoney(s.overtimePay + s.nightAllowance), showDivider = true)
                MoneyRow("平日加班", SalaryRules.formatMoney(s.weekdayPay), badge = "×1.5")
                MoneyRow("特勤加班", SalaryRules.formatMoney(s.specialPay), badge = "×2")
                MoneyRow("法定加班", SalaryRules.formatMoney(s.legalPay), badge = "×3")
                MoneyRow("夜班津贴（${s.nightDays} 天）", SalaryRules.formatMoney(s.nightAllowance))

                val deduction = s.socialFund + s.leaveDeduction
                val hasDeduction = deduction > 0
                MoneyGroup(
                    "扣款项",
                    if (hasDeduction) "−${SalaryRules.formatMoney(deduction)}" else SalaryRules.formatMoney(deduction),
                    showDivider = true,
                    deduct = hasDeduction,
                )
                MoneyRow("社保公积金", SalaryRules.formatMoney(s.socialFund), deduct = true)
                if (s.leaveHours > 0) {
                    MoneyRow("事假扣款（${OvertimeRules.formatOvertimeHours(s.leaveHours)}）", SalaryRules.formatMoney(s.leaveDeduction), deduct = true)
                }

                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryTile("应发", SalaryRules.formatMoney(s.gross), Modifier.weight(1f), bg = c.surfaceContainer)
                    SummaryTile("实发", SalaryRules.formatMoney(s.net), Modifier.weight(1f), bg = c.brandContainer)
                }
            }
        }
    }
}

@Composable
internal fun MoneyGroup(
    label: String,
    value: String,
    showDivider: Boolean = false,
    deduct: Boolean = false,
) {
    val c = AppTheme.colors
    Column(Modifier.fillMaxWidth()) {
        if (showDivider) {
            Spacer(Modifier.height(10.dp))
            AppDivider()
            Spacer(Modifier.height(8.dp))
        } else {
            Spacer(Modifier.height(2.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 分组标签：小号次要色，不再用加粗大号标题抢明细的层级
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = c.textSecondary,
                modifier = Modifier.weight(1f),
            )
            Text(
                value,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp, fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = if (deduct) c.danger else c.textPrimary,
            )
        }
        Spacer(Modifier.height(2.dp))
    }
}

@Composable
internal fun MoneyRow(label: String, value: String, badge: String? = null, deduct: Boolean = false) {
    val c = AppTheme.colors
    val isZero = value == "0.00" || value == "0"
    val amountColor = when {
        isZero -> c.textTertiary
        deduct -> c.danger
        else -> c.textPrimary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 26.dp)
            .padding(start = 12.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = c.textSecondary)
        if (badge != null) {
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(AppDimens.subRadius))
                    .background(c.surfaceContainer)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            ) {
                Text(
                    badge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = c.textSecondary,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Text(
            if (deduct && !isZero) "−$value" else value,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, fontFeatureSettings = "tnum"),
            color = amountColor,
        )
    }
}

@Composable
internal fun SummaryTile(label: String, value: String, modifier: Modifier = Modifier, bg: Color) {
    val c = AppTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(AppDimens.controlRadius))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 20.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = c.textPrimary,
        )
    }
}

@Composable
internal fun DailyDetailCard(stats: MonthStats) {
    val c = AppTheme.colors
    Column(Modifier.padding(horizontal = AppDimens.pageMargin)) {
        AppCard {
            StatHeader("每日明细")
            if (stats.overtimeDays.isEmpty()) {
                Text(
                    "这个月还没有加班记录。",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = c.textSecondary,
                )
            } else {
                val minPay = stats.overtimeDays.minOfOrNull { it.pay } ?: 0.0
                val maxPay = stats.overtimeDays.maxOfOrNull { it.pay } ?: 0.0
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    Text("日期", style = MaterialTheme.typography.labelSmall, color = c.textSecondary, modifier = Modifier.weight(1.3f))
                    Text("班次", style = MaterialTheme.typography.labelSmall, color = c.textSecondary, modifier = Modifier.weight(0.9f))
                    Text("加班", style = MaterialTheme.typography.labelSmall, color = c.textSecondary, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
                    Text("加班费", style = MaterialTheme.typography.labelSmall, color = c.textSecondary, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                }
                HorizontalDivider(thickness = 0.5.dp, color = c.rule)
                stats.overtimeDays.forEach { day ->
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 38.dp).padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(Modifier.weight(1.3f), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                DateUtils.formatMonthDay(day.date),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, fontFeatureSettings = "tnum"),
                                color = c.textPrimary,
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "周${DateUtils.weekdayLabel(day.date)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = c.textSecondary,
                            )
                        }
                        Row(Modifier.weight(0.9f), verticalAlignment = Alignment.CenterVertically) {
                            val tone = shiftTone(day.shift)
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(AppDimens.subRadius))
                                    .background(tone.bg)
                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                            ) {
                                Text(day.shift.label, fontSize = 11.sp, lineHeight = 14.sp, color = tone.ink, fontWeight = FontWeight.Medium)
                            }
                            if (day.isLegal) {
                                Spacer(Modifier.width(3.dp))
                                Text("法", fontSize = 10.sp, color = c.onWarningContainer, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            OvertimeRules.formatOvertimeHours(day.hours),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, fontFeatureSettings = "tnum"),
                            color = overtimeInk(),
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(0.8f),
                        )
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                            if (!stats.salary.hasBase) {
                                Text("—", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = c.textSecondary)
                            } else {
                                val tier = StatsCalculator.payTier(day.pay, maxPay, minPay)
                                val tone = payTierTone(tier)
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(tone.bg)
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        SalaryRules.formatMoney(day.pay),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 12.sp,
                                            lineHeight = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = tone.ink,
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = c.rule)
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("合计 ", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    Text(
                        OvertimeRules.formatOvertimeHours(stats.overtime.total),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = c.textPrimary,
                    )
                }
            }
        }
    }
}

// ───────────────────────────── 改班对话框（Web day dialog） ─────────────────────────────
