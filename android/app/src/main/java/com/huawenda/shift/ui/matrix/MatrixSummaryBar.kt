package com.huawenda.shift.ui.matrix

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huawenda.shift.domain.model.Member
import com.huawenda.shift.domain.model.Roster
import com.huawenda.shift.domain.model.ShiftType
import com.huawenda.shift.domain.roster.RosterQueries
import com.huawenda.shift.ui.theme.AppDimens
import com.huawenda.shift.ui.theme.AppTheme
import com.huawenda.shift.ui.theme.plaqueShiftDot

/**
 * 今日概览条（Web .summary）：深青三格。
 * [placeholder] 为 true 时（矩阵页翻到非当月）卡片保留，只把数值、名单、操作行换成等高空占位，不可点击。
 */
@Composable
internal fun SummaryBar(
    roster: Roster,
    members: List<Member>,
    todayKey: String,
    overrideMap: Map<String, ShiftType>,
    onCellClick: (Int) -> Unit,
    placeholder: Boolean = false,
) {
    val c = AppTheme.colors
    val data = remember(members, todayKey, overrideMap) {
        val dayList = members.filter { val s = RosterQueries.getEffectiveShift(roster, it, todayKey, overrideMap); s == ShiftType.DAY || s == ShiftType.DAY_SPECIAL }
        val nightList = members.filter { val s = RosterQueries.getEffectiveShift(roster, it, todayKey, overrideMap); s == ShiftType.NIGHT || s == ShiftType.NIGHT_SPECIAL }
        val restList = members.filter { RosterQueries.getEffectiveShift(roster, it, todayKey, overrideMap) == ShiftType.REST }
        listOf(
            Triple("今日白班", dayList, ShiftType.DAY),
            Triple("今日夜班", nightList, ShiftType.NIGHT),
            Triple("今日休息", restList, ShiftType.REST),
        )
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppDimens.pageMargin)
            .then(if (placeholder) Modifier.clearAndSetSemantics {} else Modifier),
        shape = RoundedCornerShape(AppDimens.panelRadius),
        color = c.plaqueBg,
        contentColor = c.plaqueText,
    ) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            data.forEachIndexed { index, (label, list, shift) ->
                if (index > 0) {
                    Box(Modifier.width(0.5.dp).fillMaxHeight().background(c.plaqueLine))
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .then(if (placeholder) Modifier else Modifier.clickable { onCellClick(index) })
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp, fontWeight = FontWeight.Bold),
                        color = c.plaqueMuted,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(2.dp))
                    if (placeholder) {
                        SkeletonCell()
                    } else {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                "${list.size}",
                                style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp, lineHeight = 30.sp),
                                color = c.plaqueText,
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                "人",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.plaqueMuted,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        val summary = if (list.isEmpty()) "—" else list.take(3).joinToString("、") { m ->
                            val s = RosterQueries.getEffectiveShift(roster, m, todayKey, overrideMap)
                            if (s == ShiftType.DAY_SPECIAL || s == ShiftType.NIGHT_SPECIAL) "${m.name}特" else m.name
                        } + if (list.size > 3) "…" else ""
                        Text(
                            summary,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                            color = c.plaqueMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).clip(RoundedCornerShape(2.dp)).background(plaqueShiftDot(shift)))
                            Spacer(Modifier.width(4.dp))
                            Text("查看名单 ›", style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp), color = c.plaqueAccent)
                        }
                    }
                }
            }
        }
    }
}

/** 数值 / 名单 / 操作三行的空占位，行高按字阶行高换算，翻月时不跳高。 */
@Composable
private fun SkeletonCell() {
    val bar = AppTheme.colors.plaqueLine
    val countLine = with(LocalDensity.current) { 30.sp.toDp() }
    val textLine = with(LocalDensity.current) { MaterialTheme.typography.labelMedium.lineHeight.toDp() }
    Box(Modifier.height(countLine), contentAlignment = Alignment.CenterStart) {
        SkeletonBar(width = 42.dp, height = 22.dp, color = bar)
    }
    Spacer(Modifier.height(2.dp))
    Box(Modifier.height(textLine), contentAlignment = Alignment.CenterStart) {
        SkeletonBar(width = 72.dp, height = 10.dp, color = bar)
    }
    Spacer(Modifier.height(4.dp))
    Box(Modifier.height(textLine), contentAlignment = Alignment.CenterStart) {
        SkeletonBar(width = 56.dp, height = 10.dp, color = bar)
    }
}

@Composable
private fun SkeletonBar(width: Dp, height: Dp, color: Color) {
    Box(
        Modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(4.dp))
            .background(color),
    )
}
