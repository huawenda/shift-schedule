package com.huawenda.shift.ui.matrix

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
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
import com.huawenda.shift.ui.components.WebButton
import com.huawenda.shift.ui.components.WebButtonKind
import com.huawenda.shift.ui.components.WebDivider
import com.huawenda.shift.ui.components.WebEmptyBox
import com.huawenda.shift.ui.components.WebPageHead
import com.huawenda.shift.ui.components.WebSegmented
import com.huawenda.shift.ui.components.WebTopBar
import com.huawenda.shift.ui.theme.OriginDimens
import com.huawenda.shift.ui.theme.OriginTheme
import com.huawenda.shift.ui.theme.shiftTone
import java.time.LocalDateTime

private const val NAME_COL_WIDTH = 88
private const val DAY_COL_WIDTH = 34
private const val NAME_VIEW_COL_WIDTH = 56
private const val HEADER_HEIGHT = 44
private const val ROW_HEIGHT = 38
private const val UNGROUPED = "__ungrouped__"

/**
 * 全员矩阵（复刻 Web 移动端）：
 * 顶栏 → 标题（右侧视图切换）+ 铭牌 → 深青今日概览条 → 分组胶囊 → 矩阵白板 → 图例。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatrixScreen(
    vm: AppViewModel,
    monthKey: MonthKey,
    onMonthChange: (MonthKey) -> Unit,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
) {
    val c = OriginTheme.colors
    val roster by vm.roster.collectAsState()
    val period = remember(monthKey) { Periods.getPeriod(monthKey) }

    var viewMode by rememberSaveable { mutableIntStateOf(0) } // 0 按班次，1 按姓名
    var groupFilter by rememberSaveable { mutableStateOf("__all__") }
    var summaryDetail by remember { mutableStateOf<Int?>(null) }
    var editorCell by remember { mutableStateOf<Pair<Member, String>?>(null) }
    var focusedMemberId by remember { mutableStateOf<String?>(null) }
    var focusedDate by remember { mutableStateOf<String?>(null) }

    val now = LocalDateTime.now()
    val todayWorkday = workdayKey(now)
    val overrideMap = remember(roster) { RosterQueries.getOverrideMap(roster) }
    val recordMap = remember(roster) { RosterQueries.getRecordMap(roster) }

    val groups = roster.groups
    val hasUngrouped = roster.members.any { m -> groups.none { it.id == m.groupId } }
    val activeFilter = when (groupFilter) {
        "__all__", UNGROUPED -> groupFilter
        else -> if (groups.any { it.id == groupFilter }) groupFilter else "__all__"
    }
    val visibleMembers = remember(roster, activeFilter) {
        when (activeFilter) {
            "__all__" -> roster.members
            UNGROUPED -> roster.members.filter { m -> groups.none { it.id == m.groupId } }
            else -> roster.members.filter { it.groupId == activeFilter }
        }
    }
    val dateScroll = rememberScrollState()
    val focusedDateIndex = remember(period.dates, focusedDate) {
        focusedDate?.let { period.dates.indexOf(it) } ?: -1
    }
    val shiftsByMember = remember(roster, period, visibleMembers, overrideMap) {
        visibleMembers.associate { member ->
            member.id to period.dates.map { date ->
                RosterQueries.getEffectiveShift(roster, member, date, overrideMap)
            }
        }
    }
    val patternLabels = remember(roster) {
        roster.members.associate { it.id to RosterQueries.patternLabelOf(roster, it) }
    }
    val selfId = roster.profile?.memberId
    val cellTextStyle = remember {
        TextStyle(fontSize = 11.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium)
    }
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val shiftTextLayouts = remember(textMeasurer, cellTextStyle) {
        // 按班次视图格内只显示一个字（白 / 夜 / 休 / 特 / 假）；按姓名视图仍显示姓名
        ShiftType.ALL.associateWith { textMeasurer.measure(it.short, cellTextStyle) }
    }
    val byNameCellMaxWidthPx = with(density) { (NAME_VIEW_COL_WIDTH.dp - 9.dp).toPx().toInt() }
    val cellNameLayouts = remember(textMeasurer, cellTextStyle, visibleMembers, byNameCellMaxWidthPx) {
        visibleMembers.associate {
            it.id to textMeasurer.measure(
                AnnotatedString(it.name),
                style = cellTextStyle,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                constraints = Constraints(maxWidth = byNameCellMaxWidthPx),
            )
        }
    }
    val shiftTones = ShiftType.ALL.map { shiftTone(it) }
    val nameTextStyle = remember { TextStyle(fontSize = 13.sp, lineHeight = 16.sp) }
    val subTextStyle = remember { TextStyle(fontSize = 10.sp, lineHeight = 12.sp, letterSpacing = 0.2.sp) }
    val byNameTextStyle = remember { TextStyle(fontSize = 11.sp, lineHeight = 14.sp) }
    val selfBadgeTextStyle = remember {
        TextStyle(fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold)
    }
    val selfBadgeLayout = remember(textMeasurer, selfBadgeTextStyle) {
        textMeasurer.measure(AnnotatedString("本人"), selfBadgeTextStyle)
    }
    val namePadPx = with(density) { 6.dp.toPx() }
    val nameMaxWidthPx = (with(density) { NAME_COL_WIDTH.dp.toPx() } - namePadPx * 2f).toInt()
    val badgePadPx = with(density) { 4.dp.toPx() }
    val badgeGapPx = with(density) { 4.dp.toPx() }
    val badgeWidthPx = selfBadgeLayout.size.width + badgePadPx * 2f
    val nameLayouts = remember(textMeasurer, nameTextStyle, visibleMembers, selfId, nameMaxWidthPx, badgeWidthPx) {
        visibleMembers.associate { member ->
            val reserve = if (member.id == selfId) badgeWidthPx + badgeGapPx else 0f
            val maxWidth = (nameMaxWidthPx - reserve).toInt().coerceAtLeast(1)
            member.id to textMeasurer.measure(
                AnnotatedString(member.name),
                style = nameTextStyle,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                constraints = Constraints(maxWidth = maxWidth),
            )
        }
    }
    val subTexts = remember(visibleMembers, patternLabels) {
        visibleMembers.associate { member ->
            member.id to listOfNotNull(
                patternLabels[member.id],
                member.position?.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
        }
    }
    val subLayouts = remember(textMeasurer, subTextStyle, subTexts, nameMaxWidthPx) {
        subTexts.mapValues { (_, text) ->
            textMeasurer.measure(
                AnnotatedString(text),
                style = subTextStyle,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                constraints = Constraints(maxWidth = nameMaxWidthPx),
            )
        }
    }
    val byNameLayouts = remember(textMeasurer, byNameTextStyle, subTexts, nameMaxWidthPx) {
        subTexts.mapValues { (_, text) ->
            textMeasurer.measure(
                AnnotatedString(text),
                style = byNameTextStyle,
                overflow = TextOverflow.Ellipsis,
                maxLines = 2,
                constraints = Constraints(maxWidth = nameMaxWidthPx),
            )
        }
    }

    // 关闭矩阵网格滑动到边界时的回弹 / 拉伸动效
    CompositionLocalProvider(LocalOverscrollFactory provides null) {
    Box(Modifier.fillMaxSize().background(c.canvas)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            WebTopBar(
                monthKey = monthKey,
                atCurrentMonth = Periods.compareMonth(monthKey, Periods.currentMonthKey()) == 0,
                onPrev = { onMonthChange(Periods.shiftMonth(monthKey, -1)) },
                onNext = { onMonthChange(Periods.shiftMonth(monthKey, 1)) },
                onToday = { onMonthChange(Periods.currentMonthKey()) },
                darkTheme = darkTheme,
                onToggleTheme = onToggleTheme,
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = OriginDimens.pageBottomPadding),
            ) {
                WebPageHead(
                    title = "全员矩阵",
                    meta = "${Periods.formatPeriodRange(period)} · 共 ${period.dates.size} 天",
                    trailing = {
                        WebSegmented(
                            options = listOf("按班次", "按姓名"),
                            selectedIndex = viewMode,
                            onSelect = { viewMode = it },
                        )
                    },
                )
                Spacer(Modifier.height(OriginDimens.blockGap))
                if (roster.members.isEmpty()) {
                    Box(Modifier.padding(horizontal = OriginDimens.pageMargin)) {
                        WebEmptyBox("还没有成员")
                    }
                    return@Column
                }

                SummaryBar(roster, visibleMembers, todayWorkday, overrideMap, onCellClick = { summaryDetail = it })

                if (groups.isNotEmpty() || hasUngrouped) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = OriginDimens.pageMargin),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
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
                Spacer(Modifier.height(12.dp))

                // ── 矩阵白板 ──────────────────────────────
                val dayWidth = if (viewMode == 1) NAME_VIEW_COL_WIDTH.dp else DAY_COL_WIDTH.dp
                val totalWidth = NAME_COL_WIDTH.dp + dayWidth * period.dates.size.toFloat()
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = OriginDimens.pageMargin),
                    shape = RoundedCornerShape(OriginDimens.panelRadius),
                    color = c.surface,
                    border = BorderStroke(0.5.dp, c.gridLine),
                ) {
                    Box(Modifier.fillMaxSize().horizontalScroll(dateScroll)) {
                    Column(Modifier.width(totalWidth).fillMaxHeight()) {
                        // 表头
                        Row(Modifier.width(totalWidth).height(HEADER_HEIGHT.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(NAME_COL_WIDTH.dp)
                                    .fillMaxHeight()
                                    .zIndex(1f)
                                    .offset { IntOffset(dateScroll.value, 0) }
                                    .background(c.surfaceTint)
                                    .drawBehind {
                                        val w = 0.5.dp.toPx()
                                        drawRect(c.gridLine, Offset(size.width - w, 0f), Size(w, size.height))
                                    }
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Text(
                                    if (viewMode == 1) "班序 · 岗位" else "成员",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.textSecondary,
                                    maxLines = 1,
                                )
                            }
                            Row(Modifier.weight(1f).fillMaxHeight()) {
                                period.dates.forEach { date ->
                                    val isToday = date == todayWorkday
                                    val weekend = DateUtils.isWeekend(date)
                                    val isFocused = focusedDate == date
                                    val bg = when {
                                        isFocused -> c.brandSoft
                                        isToday -> c.brandContainer
                                        weekend -> c.surfaceTint
                                        else -> Color.Transparent
                                    }
                                    Column(
                                        modifier = Modifier
                                            .width(dayWidth)
                                            .fillMaxHeight()
                                            .background(bg)
                                            .drawBehind {
                                                val w = 0.5.dp.toPx()
                                                drawRect(c.gridLine, Offset(size.width - w, 0f), Size(w, size.height))
                                                if (isToday || isFocused) {
                                                    drawRect(
                                                        c.brand,
                                                        Offset(0f, size.height - 2.dp.toPx()),
                                                        Size(size.width, 2.dp.toPx()),
                                                    )
                                                }
                                            }
                                            .clickable { focusedDate = if (isFocused) null else date },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            DateUtils.formatDayNumber(date),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontSize = 13.sp,
                                                lineHeight = 15.sp,
                                                fontFeatureSettings = "tnum",
                                                fontWeight = if (isToday || isFocused) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            color = if (isToday || isFocused) c.textPrimary else c.textSecondary,
                                        )
                                        Spacer(Modifier.height(1.dp))
                                        Text(
                                            DateUtils.weekdayLabel(date),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 11.sp),
                                            color = c.textTertiary,
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = c.gridLine)
                        // 成员行：只在矩阵内部纵向滚动，仅组合可见行
                        LazyColumn(Modifier.width(totalWidth).weight(1f)) {
                            itemsIndexed(visibleMembers, key = { _, member -> member.id }) { index, member ->
                            val shifts = shiftsByMember[member.id].orEmpty()
                            val rowFocused = focusedMemberId == member.id
                            val isSelf = selfId == member.id
                            Row(
                                modifier = Modifier
                                    .width(totalWidth)
                                    .height(ROW_HEIGHT.dp)
                                    .background(if (rowFocused) c.brandSoft else Color.Transparent)
                                    .then(
                                        if (index < visibleMembers.lastIndex) {
                                            Modifier.drawWithContent {
                                                drawContent()
                                                val w = 0.5.dp.toPx()
                                                drawRect(c.gridLine, Offset(0f, size.height - w), Size(size.width, w))
                                            }
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .pointerInput(member.id, period.dates, rowFocused) {
                                        detectTapGestures { position ->
                                            val scrollPx = dateScroll.value.toFloat()
                                            val nameWidthPx = NAME_COL_WIDTH.dp.toPx()
                                            if (position.x >= scrollPx && position.x < scrollPx + nameWidthPx) {
                                                focusedMemberId = if (rowFocused) null else member.id
                                            } else {
                                                val count = period.dates.size
                                                if (count > 0) {
                                                    val cellPx = (size.width - nameWidthPx) / count.toFloat()
                                                    val dayIndex = ((position.x - nameWidthPx) / cellPx).toInt()
                                                    if (dayIndex in 0 until count) {
                                                        editorCell = member to period.dates[dayIndex]
                                                    }
                                                }
                                            }
                                        }
                                    },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(NAME_COL_WIDTH.dp)
                                        .fillMaxHeight()
                                        .zIndex(1f)
                                        .offset { IntOffset(dateScroll.value, 0) }
                                        .background(if (rowFocused) c.brandSoft else c.surface)
                                        .drawBehind {
                                            val w = 0.5.dp.toPx()
                                            val padH = namePadPx
                                            if (rowFocused) {
                                                drawRect(c.brand, Offset.Zero, Size(2.dp.toPx(), size.height))
                                            }
                                            drawRect(c.gridLine, Offset(size.width - w, 0f), Size(w, size.height))
                                            if (viewMode == 1) {
                                                val layout = byNameLayouts[member.id]
                                                if (layout != null) {
                                                    drawText(
                                                        textLayoutResult = layout,
                                                        color = c.textPrimary,
                                                        topLeft = Offset(padH, (size.height - layout.size.height) / 2f),
                                                    )
                                                }
                                            } else {
                                                val nameLayout = nameLayouts[member.id]
                                                val subLayout = subLayouts[member.id]
                                                val nameH = nameLayout?.size?.height ?: 0
                                                val subH = subLayout?.size?.height ?: 0
                                                val top = (size.height - nameH - subH) / 2f
                                                if (nameLayout != null) {
                                                    drawText(
                                                        textLayoutResult = nameLayout,
                                                        color = c.textPrimary,
                                                        topLeft = Offset(padH, top),
                                                    )
                                                }
                                                if (subLayout != null) {
                                                    drawText(
                                                        textLayoutResult = subLayout,
                                                        color = c.textSecondary,
                                                        topLeft = Offset(padH, top + nameH),
                                                    )
                                                }
                                                if (isSelf && nameLayout != null) {
                                                    val badgeLeft = padH + nameLayout.size.width + badgeGapPx
                                                    val badgeTop = top + (nameH - selfBadgeLayout.size.height) / 2f
                                                    drawRoundRect(
                                                        color = c.brandContainer,
                                                        topLeft = Offset(badgeLeft, badgeTop),
                                                        size = Size(badgeWidthPx, selfBadgeLayout.size.height.toFloat()),
                                                        cornerRadius = CornerRadius(
                                                            OriginDimens.markRadius.toPx(),
                                                            OriginDimens.markRadius.toPx(),
                                                        ),
                                                    )
                                                    drawText(
                                                        textLayoutResult = selfBadgeLayout,
                                                        color = c.brand,
                                                        topLeft = Offset(badgeLeft + badgePadPx, badgeTop),
                                                    )
                                                }
                                            }
                                        },
                                )
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .drawBehind {
                                            val count = period.dates.size
                                            if (count == 0) return@drawBehind
                                            val cellPx = size.width.toFloat() / count
                                            val lineW = 0.5.dp.toPx()
                                            val scrollPx = dateScroll.value
                                            val viewportPx = (totalWidth.toPx() - dateScroll.maxValue).coerceAtLeast(0f)
                                            val nameWidthPx = NAME_COL_WIDTH.dp.toPx()
                                            val startIndex = ((scrollPx - cellPx) / cellPx).toInt().coerceAtLeast(0)
                                            val endIndex = ((scrollPx + viewportPx - nameWidthPx + cellPx) / cellPx)
                                                .toInt()
                                                .coerceIn(startIndex, count - 1)
                                            if (focusedDateIndex in startIndex..endIndex) {
                                                drawRect(
                                                    c.brandSoft,
                                                    Offset(focusedDateIndex * cellPx, 0f),
                                                    Size(cellPx, size.height),
                                                )
                                            }
                                            val inset = 4.dp.toPx()
                                            val pillW = cellPx - inset * 2f - lineW
                                            val pillH = size.height - inset * 2f - lineW
                                            val corner = CornerRadius(
                                                OriginDimens.markRadius.toPx(),
                                                OriginDimens.markRadius.toPx(),
                                            )
                                            for (dayIndex in startIndex..endIndex) {
                                                val shift = shifts.getOrNull(dayIndex)
                                                if (shift != null) {
                                                    val tone = shiftTones[shift.ordinal]
                                                    val left = dayIndex * cellPx + inset
                                                    drawRoundRect(
                                                        color = tone.bg,
                                                        topLeft = Offset(left, inset),
                                                        size = Size(pillW, pillH),
                                                        cornerRadius = corner,
                                                    )
                                                    val layout = if (viewMode == 1) {
                                                        cellNameLayouts[member.id]
                                                    } else {
                                                        shiftTextLayouts[shift]
                                                    }
                                                    if (layout != null) {
                                                        drawText(
                                                            textLayoutResult = layout,
                                                            color = tone.ink,
                                                            topLeft = Offset(
                                                                left + (pillW - layout.size.width) / 2f,
                                                                inset + (pillH - layout.size.height) / 2f,
                                                            ),
                                                        )
                                                    }
                                                }
                                            }
                                            for (i in maxOf(1, startIndex)..minOf(count, endIndex + 1)) {
                                                drawRect(
                                                    c.gridLine,
                                                    Offset(i * cellPx - lineW, 0f),
                                                    Size(lineW, size.height),
                                                )
                                            }
                                        },
                                ) { }
                            }
                            }
                        }
                    }
                    }
                }

                // 图例
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ShiftType.ALL.forEach { s ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(12.dp)
                                    .clip(RoundedCornerShape(OriginDimens.markRadius))
                                    .background(shiftTone(s).bg),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                s.label,
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                                color = c.textSecondary,
                            )
                        }
                    }
                }
            }
        }

        // 今日名单
        val detail = summaryDetail
        if (detail != null) {
            val shift = if (detail == 0) ShiftType.DAY else if (detail == 1) ShiftType.NIGHT else ShiftType.REST
            val title = if (detail == 0) "今日白班（含白特）" else if (detail == 1) "今日夜班（含夜特）" else "今日休息"
            val people = visibleMembers.filter { m ->
                val s = RosterQueries.getEffectiveShift(roster, m, todayWorkday, overrideMap)
                when (detail) {
                    0 -> s == ShiftType.DAY || s == ShiftType.DAY_SPECIAL
                    1 -> s == ShiftType.NIGHT || s == ShiftType.NIGHT_SPECIAL
                    else -> s == ShiftType.REST
                }
            }
            ModalBottomSheet(
                onDismissRequest = { summaryDetail = null },
                containerColor = c.surface,
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "${DateUtils.formatMonthDay(todayWorkday)} · 周${DateUtils.weekdayLabel(todayWorkday)} · ${people.size} 人",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    WebDivider()
                    if (people.isEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text("今天没有${shift.label}人员", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    }
                    people.forEach { m ->
                        val s = RosterQueries.getEffectiveShift(roster, m, todayWorkday, overrideMap)
                        val special = s == ShiftType.DAY_SPECIAL || s == ShiftType.NIGHT_SPECIAL
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(m.name, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                            if (special) {
                                Spacer(Modifier.width(6.dp))
                                val tone = shiftTone(s)
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(OriginDimens.markRadius))
                                        .background(tone.bg)
                                        .padding(horizontal = 4.dp),
                                ) {
                                    Text("特", fontSize = 10.sp, color = tone.ink, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            if (!m.position.isNullOrBlank()) {
                                Text(m.position!!, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                            }
                        }
                    }
                }
            }
        }

        // 改班弹层
        val cell = editorCell
        if (cell != null) {
            val (member, date) = cell
            val existing = recordMap[overrideKey(member.id, date)]
            val template = RosterQueries.getTemplateShift(roster, member, date)
            MatrixShiftDialog(
                memberName = member.name,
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
        color = if (selected) c.brandSoft else c.surface,
        border = if (selected) null else BorderStroke(0.5.dp, c.rule),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
            color = if (selected) c.brand else c.textSecondary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

/** 今日概览条（Web .summary）：深青三格。 */
@Composable
private fun SummaryBar(
    roster: Roster,
    members: List<Member>,
    todayKey: String,
    overrideMap: Map<String, ShiftType>,
    onCellClick: (Int) -> Unit,
) {
    val c = OriginTheme.colors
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = OriginDimens.pageMargin),
        shape = RoundedCornerShape(OriginDimens.panelRadius),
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
                        .clickable { onCellClick(index) }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp, fontWeight = FontWeight.Bold),
                        color = c.plaqueMuted,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(2.dp))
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
                        Box(Modifier.size(7.dp).clip(RoundedCornerShape(2.dp)).background(com.huawenda.shift.ui.theme.plaqueShiftDot(shift)))
                        Spacer(Modifier.width(4.dp))
                        Text("查看名单 ›", style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp), color = c.plaqueAccent)
                    }
                }
            }
        }
    }
}

/** 矩阵改班对话框（Web 居中弹层，仅班次）。 */
@Composable
private fun MatrixShiftDialog(
    memberName: String,
    date: String,
    existing: DayOverride?,
    template: ShiftType?,
    onDismiss: () -> Unit,
    onRestore: () -> Unit,
    onSave: (ShiftType) -> Unit,
) {
    val c = OriginTheme.colors
    var selected by remember { mutableStateOf(existing?.shift ?: template ?: ShiftType.DAY) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = c.surface,
                border = BorderStroke(0.5.dp, c.divider),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(memberName, style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp), color = c.textPrimary)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "${date.substring(5, 7)}/${date.substring(8, 10)} · 周${DateUtils.weekdayLabel(date)} · 默认 ${template?.label ?: "-"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textSecondary,
                            )
                        }
                        Box(
                            modifier = Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "关闭", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                    WebDivider()
                    Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ShiftType.ALL.chunked(3).forEach { rowShifts ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rowShifts.forEach { s ->
                                        val isSelected = s == selected
                                        val tone = shiftTone(s)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .clip(RoundedCornerShape(OriginDimens.controlRadius))
                                                .background(tone.bg)
                                                .clickable { selected = s },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                s.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = tone.ink,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            )
                                            if (isSelected) {
                                                Icon(
                                                    Icons.Filled.Check,
                                                    contentDescription = null,
                                                    tint = tone.ink,
                                                    modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).size(13.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        val existingHours = existing?.overtimeHours ?: 0.0
                        if (existingHours > 0 && !OvertimeRules.canRecordOvertime(selected)) {
                            Spacer(Modifier.height(12.dp))
                            Surface(shape = RoundedCornerShape(OriginDimens.controlRadius), color = c.warningContainer) {
                                Text(
                                    "这天有 +${OvertimeRules.formatOvertimeHours(existingHours)} 加班记录，改为${selected.label}会一并清除。",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                    color = c.onWarningContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                    WebDivider()
                    Column(Modifier.fillMaxWidth().background(c.surfaceContainer).padding(16.dp)) {
                        WebButton(
                            text = "保存",
                            onClick = { onSave(selected) },
                            modifier = Modifier.fillMaxWidth().height(38.dp),
                            kind = WebButtonKind.Primary,
                        )
                        Spacer(Modifier.height(8.dp))
                        WebButton(
                            text = "取消",
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth().height(38.dp),
                        )
                        if (existing != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "恢复默认",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                color = c.textSecondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(OriginDimens.controlRadius))
                                    .clickable(onClick = onRestore)
                                    .padding(horizontal = 4.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
