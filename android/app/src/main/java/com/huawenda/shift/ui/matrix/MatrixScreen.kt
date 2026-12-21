package com.huawenda.shift.ui.matrix

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.huawenda.shift.domain.model.DayOverride
import com.huawenda.shift.domain.model.Member
import com.huawenda.shift.domain.model.Roster
import com.huawenda.shift.domain.model.ShiftType
import com.huawenda.shift.domain.model.overrideKey
import com.huawenda.shift.domain.period.MonthKey
import com.huawenda.shift.domain.period.Period
import com.huawenda.shift.domain.period.Periods
import com.huawenda.shift.domain.roster.RosterCommands
import com.huawenda.shift.domain.roster.RosterQueries
import com.huawenda.shift.domain.rules.OvertimeRules
import com.huawenda.shift.ui.AppViewModel
import com.huawenda.shift.ui.components.CircleIconButton
import com.huawenda.shift.ui.components.EmptyState
import com.huawenda.shift.ui.components.MonthNavRow
import com.huawenda.shift.ui.components.OriginPrimaryButton
import com.huawenda.shift.ui.components.OriginSecondaryButton
import com.huawenda.shift.ui.components.OriginTopBar
import com.huawenda.shift.ui.components.SegmentedTabs
import com.huawenda.shift.ui.components.SectionCard
import com.huawenda.shift.ui.components.ShiftChip
import com.huawenda.shift.ui.components.shiftTone
import com.huawenda.shift.ui.theme.OriginTheme
import java.time.LocalDateTime

private const val NAME_COL_WIDTH = 86
private const val DAY_COL_WIDTH = 32
private const val HEADER_HEIGHT = 36
private const val ROW_HEIGHT = 46
private const val UNGROUPED = "__ungrouped__"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatrixScreen(vm: AppViewModel) {
    val c = OriginTheme.colors
    val roster by vm.roster.collectAsState()
    var monthKey by remember { mutableStateOf(Periods.currentMonthKey()) }
    val period = remember(monthKey) { Periods.getPeriod(monthKey) }

    // 视图 / 分组筛选在离开再回来时保持（Tab 切换时组件重组，用 rememberSaveable 保留）
    var viewMode by rememberSaveable { mutableIntStateOf(0) } // 0 按班次，1 按姓名
    var groupFilter by rememberSaveable { mutableStateOf("__all__") }

    var summaryDetail by remember { mutableStateOf<Int?>(null) } // 0 白班 1 夜班 2 休息
    var editorCell by remember { mutableStateOf<Pair<Member, String>?>(null) }
    var focusedMemberId by remember { mutableStateOf<String?>(null) }
    var focusedDate by remember { mutableStateOf<String?>(null) }

    val now = LocalDateTime.now()
    val todayWorkday = workdayKey(now)
    val overrideMap = remember(roster) { RosterQueries.getOverrideMap(roster) }
    val recordMap = remember(roster) { RosterQueries.getRecordMap(roster) }

    val groups = roster.groups
    val hasUngrouped = roster.members.any { m -> groups.none { it.id == m.groupId } }
    val visibleMembers = remember(roster, groupFilter) {
        when (groupFilter) {
            "__all__" -> roster.members
            UNGROUPED -> roster.members.filter { m -> groups.none { it.id == m.groupId } }
            else -> roster.members.filter { it.groupId == groupFilter }
        }
    }
    // 筛选的组被删掉时退回全部
    val activeFilter = if (groupFilter != "__all__" && groupFilter != UNGROUPED && groups.none { it.id == groupFilter }) "__all__" else groupFilter

    Box(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            OriginTopBar(title = "全员矩阵")
            MonthNavRow(
                monthKey = monthKey,
                isCurrent = Periods.compareMonth(monthKey, Periods.currentMonthKey()) == 0,
                onPrev = { monthKey = Periods.shiftMonth(monthKey, -1) },
                onNext = { monthKey = Periods.shiftMonth(monthKey, 1) },
                onToday = { monthKey = Periods.currentMonthKey() },
            )
            if (roster.members.isEmpty()) {
                EmptyState("还没有成员", "请先到「设置 → 人员配置」添加成员")
                return@Column
            }

            SummaryBar(roster, todayWorkday, overrideMap, onCellClick = { summaryDetail = it })
            Spacer(Modifier.height(10.dp))

            // 工具行：视图切换 + 分组筛选
            Column(Modifier.padding(horizontal = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SegmentedTabs(
                        options = listOf("按班次", "按姓名"),
                        selectedIndex = viewMode,
                        onSelect = { viewMode = it },
                        modifier = Modifier.width(160.dp),
                    )
                    Text("${visibleMembers.size} 人 · ${period.dates.size} 天", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GroupChip("全部", activeFilter == "__all__") { groupFilter = "__all__" }
                    groups.forEach { group ->
                        GroupChip(group.name, activeFilter == group.id) { groupFilter = group.id }
                    }
                    if (hasUngrouped) {
                        GroupChip("未分组", activeFilter == UNGROUPED) { groupFilter = UNGROUPED }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            // 矩阵卡片：左列姓名固定，右侧日期区横向滚动；表头与行共享同一横向滚动
            SectionCard {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    // 固定姓名列
                    Column(Modifier.width(NAME_COL_WIDTH.dp)) {
                        Box(Modifier.height(HEADER_HEIGHT.dp).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                            Text(
                                if (viewMode == 1) "班序 · 岗位" else "成员",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textSecondary,
                                modifier = Modifier.padding(start = 12.dp),
                            )
                        }
                        visibleMembers.forEach { member ->
                            val rowFocused = focusedMemberId == member.id
                            Row(
                                modifier = Modifier
                                    .height(ROW_HEIGHT.dp)
                                    .fillMaxWidth()
                                    .background(if (rowFocused) c.surfaceSelected else Color.Transparent)
                                    .clickable { focusedMemberId = if (rowFocused) null else member.id }
                                    .padding(start = 12.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val pattern = RosterQueries.patternLabelOf(roster, member)
                                val sub = listOfNotNull(pattern, member.position?.takeIf { it.isNotBlank() }).joinToString(" · ")
                                if (viewMode == 1) {
                                    Text(sub, style = MaterialTheme.typography.labelMedium, color = c.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                } else {
                                    Column {
                                        Text(member.name, style = MaterialTheme.typography.titleSmall, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(sub, style = MaterialTheme.typography.labelSmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }

                    // 日期网格（横向滚动）
                    Column(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                        // 表头：日期
                        Row(Modifier.height(HEADER_HEIGHT.dp)) {
                            period.dates.forEach { date ->
                                val isToday = date == todayWorkday
                                val colFocused = focusedDate == date
                                Box(
                                    modifier = Modifier
                                        .width(DAY_COL_WIDTH.dp)
                                        .height(HEADER_HEIGHT.dp)
                                        .background(
                                            when {
                                                isToday -> c.brandContainer
                                                colFocused -> c.surfaceSelected
                                                else -> Color.Transparent
                                            }
                                        )
                                        .clickable { focusedDate = if (colFocused) null else date },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        DateUtils.formatDayNumber(date),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isToday) c.brand else c.textSecondary,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                    )
                                }
                            }
                        }
                        // 每个成员一行
                        visibleMembers.forEach { member ->
                            val rowFocused = focusedMemberId == member.id
                            Row(Modifier.height(ROW_HEIGHT.dp)) {
                                period.dates.forEach { date ->
                                    val shift = RosterQueries.getEffectiveShift(roster, member, date, overrideMap)
                                    val isToday = date == todayWorkday
                                    val colFocused = focusedDate == date
                                    val tone = shift?.let { shiftTone(it) }
                                    val outerBg = when {
                                        rowFocused || colFocused -> c.surfaceSelected
                                        isToday -> c.brandContainer.copy(alpha = 0.55f)
                                        else -> Color.Transparent
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(DAY_COL_WIDTH.dp)
                                            .height(ROW_HEIGHT.dp)
                                            .background(outerBg)
                                            .clickable { editorCell = member to date }
                                            .padding(2.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (shift != null && tone != null) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(38.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(tone.bg),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    if (viewMode == 1) member.name.take(2) else shift.short,
                                                    color = tone.ink,
                                                    fontSize = if (viewMode == 1) 10.sp else 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    textAlign = TextAlign.Center,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 图例
            Spacer(Modifier.height(12.dp))
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    listOf(ShiftType.DAY, ShiftType.NIGHT, ShiftType.REST),
                    listOf(ShiftType.DAY_SPECIAL, ShiftType.NIGHT_SPECIAL, ShiftType.LEAVE),
                ).forEach { rowShifts ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        rowShifts.forEach { s ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.width(22.dp).height(18.dp).clip(RoundedCornerShape(6.dp)).background(shiftTone(s).bg))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    if (s == ShiftType.DAY_SPECIAL) "白特" else if (s == ShiftType.NIGHT_SPECIAL) "夜特" else s.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.textSecondary,
                                )
                            }
                        }
                    }
                }
                Text("点成员姓名聚焦整行，点日期表头聚焦整列；点格子改当天班次（加班在月度概览的个人日历里记）。", style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
            }
        }

        // 概览条名单浮层
        val detail = summaryDetail
        if (detail != null) {
            val shift = if (detail == 0) ShiftType.DAY else if (detail == 1) ShiftType.NIGHT else ShiftType.REST
            val title = if (detail == 0) "今日白班（含白特）" else if (detail == 1) "今日夜班（含夜特）" else "今日休息"
            val people = roster.members.filter { m ->
                val s = RosterQueries.getEffectiveShift(roster, m, todayWorkday, overrideMap)
                when (detail) {
                    0 -> s == ShiftType.DAY || s == ShiftType.DAY_SPECIAL
                    1 -> s == ShiftType.NIGHT || s == ShiftType.NIGHT_SPECIAL
                    else -> s == ShiftType.REST
                }
            }
            ModalBottomSheet(onDismissRequest = { summaryDetail = null }, containerColor = c.surface) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
                    Text("${DateUtils.formatMonthDay(todayWorkday)} · ${people.size} 人", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    Spacer(Modifier.height(12.dp))
                    if (people.isEmpty()) {
                        Text("今天没有${shift.label}人员", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    }
                    people.forEach { m ->
                        val s = RosterQueries.getEffectiveShift(roster, m, todayWorkday, overrideMap)
                        val special = s == ShiftType.DAY_SPECIAL || s == ShiftType.NIGHT_SPECIAL
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(m.name, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                            if (special) {
                                Spacer(Modifier.width(6.dp))
                                Surface(shape = RoundedCornerShape(6.dp), color = c.warning.copy(alpha = 0.18f)) {
                                    Text("特", style = MaterialTheme.typography.labelSmall, color = c.textPrimary, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            if (!m.position.isNullOrBlank()) {
                                Text(m.position!!, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                            }
                        }
                    }
                }
            }
        }

        // 矩阵改班弹层：只改班次
        val cell = editorCell
        if (cell != null) {
            val (member, date) = cell
            val existing = recordMap[overrideKey(member.id, date)]
            val template = RosterQueries.getTemplateShift(roster, member, date)
            MatrixShiftEditor(
                member = member,
                date = date,
                existing = existing,
                template = template,
                onDismiss = { editorCell = null },
                onRestore = {
                    vm.commit { RosterCommands.restoreDay(it, member.id, date) }
                    editorCell = null
                },
                onSave = { shift ->
                    vm.commit { RosterCommands.applyShiftEdit(it, member.id, date, shift) }
                    editorCell = null
                },
            )
        }
    }
}

/** 工作日：夜班跨零点时 00:00–08:00 仍属于前一天 */
private fun workdayKey(now: LocalDateTime): String {
    val date = if (now.hour < 8) now.toLocalDate().minusDays(1) else now.toLocalDate()
    return DateUtils.formatDateKey(date)
}

@Composable
private fun GroupChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = OriginTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) c.brandContainer else c.surfaceContainer,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) c.brand else c.textSecondary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun SummaryBar(roster: Roster, todayKey: String, overrideMap: Map<String, ShiftType>, onCellClick: (Int) -> Unit) {
    val c = OriginTheme.colors
    val dayList = roster.members.filter { val s = RosterQueries.getEffectiveShift(roster, it, todayKey, overrideMap); s == ShiftType.DAY || s == ShiftType.DAY_SPECIAL }
    val nightList = roster.members.filter { val s = RosterQueries.getEffectiveShift(roster, it, todayKey, overrideMap); s == ShiftType.NIGHT || s == ShiftType.NIGHT_SPECIAL }
    val restList = roster.members.filter { RosterQueries.getEffectiveShift(roster, it, todayKey, overrideMap) == ShiftType.REST }
    val data = listOf(
        Triple("今日白班", dayList, ShiftType.DAY),
        Triple("今日夜班", nightList, ShiftType.NIGHT),
        Triple("今日休息", restList, ShiftType.REST),
    )
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        shape = RoundedCornerShape(18.dp),
        color = c.surface,
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
            data.forEachIndexed { index, (label, list, shift) ->
                if (index > 0) {
                    Box(Modifier.width(1.dp).height(64.dp).background(c.divider).align(Alignment.CenterVertically))
                }
                Column(
                    modifier = Modifier.weight(1f).clickable { onCellClick(index) }.padding(horizontal = 10.dp),
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("${list.size}", style = MaterialTheme.typography.headlineSmall, color = c.textPrimary, fontWeight = FontWeight.SemiBold)
                        Text(" 人", style = MaterialTheme.typography.labelSmall, color = c.textSecondary, modifier = Modifier.padding(bottom = 4.dp))
                    }
                    if (list.isEmpty()) {
                        Text("—", style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
                    } else {
                        val summary = list.take(3).joinToString("、") { m ->
                            val s = RosterQueries.getEffectiveShift(roster, m, todayKey, overrideMap)
                            if (s == ShiftType.DAY_SPECIAL || s == ShiftType.NIGHT_SPECIAL) "${m.name}特" else m.name
                        }
                        Text(
                            summary + if (list.size > 3) " 等" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(10.dp).height(10.dp).clip(RoundedCornerShape(3.dp)).background(shiftTone(shift).bg))
                        Spacer(Modifier.width(4.dp))
                        Text("查看名单", style = MaterialTheme.typography.labelSmall, color = c.brand)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MatrixShiftEditor(
    member: Member,
    date: String,
    existing: DayOverride?,
    template: ShiftType?,
    onDismiss: () -> Unit,
    onRestore: () -> Unit,
    onSave: (ShiftType) -> Unit,
) {
    val c = OriginTheme.colors
    var selected by remember { mutableStateOf(existing?.shift ?: template ?: ShiftType.DAY) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text(
                "${member.name} · ${date.substring(5, 7)}月${date.substring(8, 10)}日 周${DateUtils.weekdayLabel(date)}",
                style = MaterialTheme.typography.titleLarge,
                color = c.textPrimary,
            )
            if (template != null) {
                Text("默认班次：${template.label}", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            }
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ShiftType.ALL.chunked(3).forEach { rowShifts ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowShifts.forEach { s ->
                            val isSelected = s == selected
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(shiftTone(s).bg)
                                    .then(if (isSelected) Modifier.border(2.dp, c.brand, RoundedCornerShape(12.dp)) else Modifier)
                                    .clickable { selected = s },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(s.label, style = MaterialTheme.typography.titleSmall, color = shiftTone(s).ink, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium)
                            }
                        }
                    }
                }
            }
            val existingHours = existing?.overtimeHours ?: 0.0
            if (existingHours > 0 && !OvertimeRules.canRecordOvertime(selected)) {
                Spacer(Modifier.height(12.dp))
                Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFFFFF3DC)) {
                    Text(
                        "这天有 +${OvertimeRules.formatOvertimeHours(existingHours)} 加班记录，改为${selected.label}会一并清除。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF7A3F0A),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (existing != null) {
                    TextButton(onClick = onRestore) { Text("恢复默认", color = c.danger) }
                }
                Spacer(Modifier.weight(1f))
                OriginSecondaryButton("取消", onClick = onDismiss)
                OriginPrimaryButton("保存", onClick = { onSave(selected) })
            }
        }
    }
}
