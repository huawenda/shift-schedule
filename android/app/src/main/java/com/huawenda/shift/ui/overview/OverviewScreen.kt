package com.huawenda.shift.ui.overview

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.huawenda.shift.data.io.FileIo
import com.huawenda.shift.domain.backup.BackupCodec
import com.huawenda.shift.domain.backup.BackupParseException
import com.huawenda.shift.domain.calendar.CalendarMeta
import com.huawenda.shift.domain.calendar.LunarMeta
import com.huawenda.shift.domain.date.DateUtils
import com.huawenda.shift.domain.model.DayOverride
import com.huawenda.shift.domain.model.DayRecordInput
import com.huawenda.shift.domain.model.Member
import com.huawenda.shift.domain.model.Roster
import com.huawenda.shift.domain.model.ShiftType
import com.huawenda.shift.domain.model.SalaryRules
import com.huawenda.shift.domain.model.TodoRules
import com.huawenda.shift.domain.model.overrideKey
import com.huawenda.shift.domain.period.CalendarCell
import com.huawenda.shift.domain.period.MonthKey
import com.huawenda.shift.domain.period.Period
import com.huawenda.shift.domain.period.Periods
import com.huawenda.shift.domain.roster.RosterCommands
import com.huawenda.shift.domain.roster.RosterQueries
import com.huawenda.shift.domain.rules.LeaveDuration
import com.huawenda.shift.domain.rules.OVERTIME_STEP
import com.huawenda.shift.domain.rules.OvertimeRules
import com.huawenda.shift.domain.shift.CurrentShift
import com.huawenda.shift.domain.stats.MonthStats
import com.huawenda.shift.domain.stats.StatsCalculator
import com.huawenda.shift.ui.AppViewModel
import com.huawenda.shift.ui.components.BottomBarFadeScrim
import com.huawenda.shift.ui.components.WebButton
import com.huawenda.shift.ui.components.WebButtonKind
import com.huawenda.shift.ui.components.WebCard
import com.huawenda.shift.ui.components.WebDialog
import com.huawenda.shift.ui.components.WebDialogNotice
import com.huawenda.shift.ui.components.WebDivider
import com.huawenda.shift.ui.components.WebEmptyBox
import com.huawenda.shift.ui.components.WebPageHead
import com.huawenda.shift.ui.components.WebSectionHeader
import com.huawenda.shift.ui.components.WebSegmented
import com.huawenda.shift.ui.components.WebShiftPill
import com.huawenda.shift.ui.components.TextFieldCore
import com.huawenda.shift.ui.components.WebTextField
import com.huawenda.shift.ui.components.WebTopBar
import com.huawenda.shift.ui.components.floatingBottomBarInset
import com.huawenda.shift.ui.theme.OriginDimens
import com.huawenda.shift.ui.theme.OriginTheme
import com.huawenda.shift.ui.theme.legalBadgeTone
import com.huawenda.shift.ui.theme.overtimeBadgeTone
import com.huawenda.shift.ui.theme.overtimeInk
import com.huawenda.shift.ui.theme.plaqueShiftDot
import com.huawenda.shift.ui.theme.shiftTone
import com.huawenda.shift.ui.theme.todoToneBg
import com.huawenda.shift.ui.theme.todoToneInk
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 月度概览（复刻 Web 移动端）：
 * 顶栏 → 页面标题与铭牌 → 深青值班牌 → 圆角日历格子 → 待办卡 → 四块统计。
 */
@Composable
fun OverviewScreen(
    vm: AppViewModel,
    monthKey: MonthKey,
    onMonthChange: (MonthKey) -> Unit,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
) {
    val roster by vm.roster.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var notice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(notice) {
        if (notice != null) { delay(3200); notice = null }
    }
    var editorDate by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<Pair<Roster, String>?>(null) }

    val self = RosterQueries.getSelf(roster)
    val period = remember(monthKey) { Periods.getPeriod(monthKey) }
    val monthStats: MonthStats? = remember(roster, period, self) {
        if (self == null) null else StatsCalculator.computeMonthStats(roster, self, period)
    }
    val now = remember { LocalDateTime.now() }
    val atCurrent = Periods.compareMonth(monthKey, Periods.currentMonthKey()) == 0
    // 内容允许穿过悬浮底栏：底部留出足够内边距 + 渐隐遮罩
    val barInset = floatingBottomBarInset()

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    FileIo.writeText(context.contentResolver, uri, BackupCodec.backupText(roster))
                    notice = "已导出备份"
                } catch (e: Exception) {
                    notice = e.message ?: "导出失败"
                }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val text = FileIo.readText(context.contentResolver, uri)
                    val result = BackupCodec.parseBackup(text)
                    pendingImport = result.roster to "导入将覆盖现有数据：${result.memberCount} 位成员、${result.overrideCount} 条记录、${result.todoCount} 条待办"
                } catch (e: BackupParseException) {
                    notice = e.message
                } catch (e: Exception) {
                    notice = e.message ?: "导入失败"
                }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(OriginTheme.colors.canvas)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            WebTopBar(
                monthKey = monthKey,
                atCurrentMonth = atCurrent,
                onPrev = { onMonthChange(Periods.shiftMonth(monthKey, -1)) },
                onNext = { onMonthChange(Periods.shiftMonth(monthKey, 1)) },
                onToday = { onMonthChange(Periods.currentMonthKey()) },
                darkTheme = darkTheme,
                onToggleTheme = onToggleTheme,
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = OriginDimens.pageBottomPadding + barInset),
            ) {
                val meta = buildString {
                    append(Periods.formatPeriodRange(period))
                    append(" · 共 ${period.dates.size} 天")
                    if (self != null) {
                        append(" · ${self.name}")
                        val pattern = RosterQueries.patternLabelOf(roster, self)
                        if (pattern.isNotBlank()) append(" · $pattern")
                    }
                }
                WebPageHead(title = "月度概览", meta = meta)
                Spacer(Modifier.height(OriginDimens.blockGap))

                if (self == null) {
                    Box(Modifier.padding(horizontal = OriginDimens.pageMargin)) {
                        WebEmptyBox("还没有设置本人")
                    }
                } else {
                    ValuePlaque(roster, self, period, monthStats, now)
                    Spacer(Modifier.height(OriginDimens.blockGap))
                    MonthCalendar(
                        roster = roster,
                        self = self,
                        period = period,
                        now = now,
                        onDayClick = { editorDate = it },
                    )
                    Spacer(Modifier.height(OriginDimens.blockGap))
                    TodoCard(
                        roster = roster,
                        period = period,
                        onToggle = { id -> vm.commit { RosterCommands.toggleTodo(it, id) } },
                    )
                    if (monthStats != null) {
                        Spacer(Modifier.height(OriginDimens.blockGap))
                        StatsSection(monthStats)
                    }
                }
            }
        }

        // 底部渐隐：内容滚到悬浮底栏下方时在栏上沿渐隐到画布色
        BottomBarFadeScrim(Modifier.align(Alignment.BottomCenter))

        if (notice != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier.align(Alignment.BottomCenter).padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = barInset + 8.dp),
                shadowElevation = 4.dp,
            ) {
                Text(notice!!, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
            }
        }

        if (editorDate != null && self != null) {
            val date = editorDate!!
            val existing = RosterQueries.getDayRecord(roster, self.id, date)
            DayEditorDialog(
                memberName = self.name,
                date = date,
                existing = existing,
                templateShift = RosterQueries.getTemplateShift(roster, self, date),
                todos = TodoRules.todosOfDate(roster.todos, date),
                onDismiss = { editorDate = null },
                onRestore = {
                    vm.commit { RosterCommands.restoreDay(it, self.id, date) }
                    editorDate = null
                },
                onSave = { input ->
                    vm.commit { RosterCommands.applyDayRecord(it, self.id, date, input) }
                    editorDate = null
                },
                onAddTodo = { text -> vm.commit { RosterCommands.addTodo(it, date, text) } },
                onToggleTodo = { id -> vm.commit { RosterCommands.toggleTodo(it, id) } },
                onRemoveTodo = { id -> vm.commit { RosterCommands.removeTodo(it, id) } },
            )
        }

        pendingImport?.let { (incoming, message) ->
            WebDialog(
                title = "确认导入备份？",
                onDismiss = { pendingImport = null },
                content = { WebDialogNotice(message, danger = true) },
                actions = {
                    WebButton("取消", onClick = { pendingImport = null }, modifier = Modifier.weight(1f).height(40.dp))
                    WebButton(
                        "覆盖导入",
                        onClick = {
                            vm.replaceRoster(incoming)
                            pendingImport = null
                            notice = "导入成功：${incoming.members.size} 位成员、${incoming.overrides.size} 条记录、${incoming.todos.size} 条待办"
                        },
                        modifier = Modifier.weight(1f).height(40.dp),
                        kind = WebButtonKind.Primary,
                    )
                },
            )
        }
    }
}

// ───────────────────────────── 值班牌 ─────────────────────────────

@Composable
private fun ValuePlaque(roster: Roster, self: Member, period: Period, stats: MonthStats?, now: LocalDateTime) {
    val c = OriginTheme.colors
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = OriginDimens.pageMargin),
        shape = RoundedCornerShape(OriginDimens.panelRadius),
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
                                                if (shift != null) plaqueShiftDot(shift) else Color(0xFFFDE68A),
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

private fun ShiftType.durationHours(): Int = when (this) {
    ShiftType.DAY, ShiftType.NIGHT, ShiftType.DAY_SPECIAL, ShiftType.NIGHT_SPECIAL -> 12
    ShiftType.REST, ShiftType.LEAVE -> 0
}

private val HM = DateTimeFormatter.ofPattern("HH:mm")

private fun fmtDays(v: Double): String = if (v == Math.floor(v)) v.toInt().toString() else v.toString()

// ───────────────────────────── 日历 ─────────────────────────────

@Composable
private fun MonthCalendar(
    roster: Roster,
    self: Member,
    period: Period,
    now: LocalDateTime,
    onDayClick: (String) -> Unit,
) {
    val c = OriginTheme.colors
    val grid = remember(period) { Periods.buildCalendarGrid(period) }
    val metas = remember(grid) { grid.associate { it.date to LunarMeta.getCalendarMeta(it.date) } }
    val recordMap = remember(roster) { RosterQueries.getRecordMap(roster) }
    val overrideMap = remember(roster) { RosterQueries.getOverrideMap(roster) }
    val todoDates = remember(roster) { roster.todos.filter { !it.done }.map { it.date }.toSet() }
    val todayKey = DateUtils.formatDateKey(now.toLocalDate())

    Column(Modifier.fillMaxWidth().padding(horizontal = OriginDimens.pageMargin)) {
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
private fun CalendarDayCell(
    cell: CalendarCell,
    meta: CalendarMeta,
    shift: ShiftType?,
    record: DayOverride?,
    hasTodo: Boolean,
    isToday: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = OriginTheme.colors
    val shape = RoundedCornerShape(OriginDimens.controlRadius)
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
                        .clip(RoundedCornerShape(OriginDimens.subRadius))
                        .background(legalTone.bg)
                        .border(0.5.dp, c.warningSolid, RoundedCornerShape(OriginDimens.subRadius))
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
                                .clip(RoundedCornerShape(OriginDimens.markRadius))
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
                                .clip(RoundedCornerShape(OriginDimens.subRadius))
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
                WebShiftPill(
                    shift = shift,
                    modifier = Modifier.fillMaxWidth().alpha(if (cell.inPeriod) 1f else 0.6f),
                )
            }
        }
    }
}

// ───────────────────────────── 待办 ─────────────────────────────

@Composable
private fun TodoCard(
    roster: Roster,
    period: Period,
    onToggle: (String) -> Unit,
) {
    val c = OriginTheme.colors
    val dateSet = remember(period) { period.dates.toSet() }
    val periodTodos = remember(roster, period) { roster.todos.filter { it.date in dateSet } }
    val todos = remember(periodTodos) { TodoRules.groupTodosByDate(periodTodos) }
    val summary = remember(periodTodos) { TodoRules.summarizeTodos(periodTodos) }

    WebCard(modifier = Modifier.padding(horizontal = OriginDimens.pageMargin)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("待办", style = MaterialTheme.typography.titleLarge, color = c.textPrimary, modifier = Modifier.weight(1f))
            Text(
                if (summary.total == 0) "本月暂无" else "${summary.total} 项 · ${summary.pending} 项未完成",
                style = MaterialTheme.typography.labelMedium,
                color = c.textSecondary,
            )
        }
        Spacer(Modifier.height(8.dp))
        WebDivider()
        Spacer(Modifier.height(12.dp))
        if (todos.isEmpty()) {
            WebEmptyBox("这个月还没有待办。")
        } else {
            todos.forEach { group ->
                Text(
                    "${group.date.substring(5, 7)}月${group.date.substring(8, 10)}日 周${DateUtils.weekdayLabel(group.date)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textSecondary,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                )
                group.todos.forEach { todo ->
                    TodoRow(todo = todo, onToggle = onToggle, onRemove = null)
                }
            }
        }
    }
}

/** 单条待办：圆形勾选 + 色底文字；`onRemove` 为空时（待办卡片）不显示删除按钮。 */
@Composable
private fun TodoRow(
    todo: com.huawenda.shift.domain.model.Todo,
    onToggle: (String) -> Unit,
    onRemove: ((String) -> Unit)?,
) {
    val c = OriginTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .padding(end = 8.dp)
                .size(20.dp)
                .clip(CircleShape)
                .then(
                    if (todo.done) Modifier.background(c.brand)
                    else Modifier.border(1.5.dp, c.controlOutline, CircleShape),
                )
                .clickable { onToggle(todo.id) },
            contentAlignment = Alignment.Center,
        ) {
            if (todo.done) {
                Icon(Icons.Filled.Check, contentDescription = "已完成", tint = Color.White, modifier = Modifier.size(13.dp))
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(todoToneBg(todo.tone))
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Text(
                todo.text,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                color = todoToneInk(todo.tone),
                textDecoration = if (todo.done) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onRemove != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable { onRemove(todo.id) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Close, contentDescription = "删除待办", tint = c.textSecondary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

// ───────────────────────────── 统计 ─────────────────────────────

@Composable
private fun StatsSection(stats: MonthStats) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        DayCountsCard(stats)
        OvertimeChartCard(stats)
        SalaryCard(stats)
        DailyDetailCard(stats)
    }
}

@Composable
private fun StatHeader(title: String, note: String? = null) {
    val c = OriginTheme.colors
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = c.textPrimary, modifier = Modifier.weight(1f))
            if (note != null) {
                Text(note, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            }
        }
        Spacer(Modifier.height(8.dp))
        WebDivider()
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun DayCountsCard(stats: MonthStats) {
    val c = OriginTheme.colors
    val cards = listOf(
        Triple("白班", stats.days.day, ShiftType.DAY),
        Triple("夜班", stats.days.night, ShiftType.NIGHT),
        Triple("休息", stats.days.rest, ShiftType.REST),
        Triple("特勤", stats.days.daySpecial + stats.days.nightSpecial, ShiftType.DAY_SPECIAL),
        Triple("事假", stats.days.leave, ShiftType.LEAVE),
        Triple("法定", stats.days.legal, null as ShiftType?),
    )
    Column(Modifier.padding(horizontal = OriginDimens.pageMargin)) {
        WebCard {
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
                                    .clip(RoundedCornerShape(OriginDimens.controlRadius))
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
private fun OvertimeChartCard(stats: MonthStats) {
    val c = OriginTheme.colors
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
    Column(Modifier.padding(horizontal = OriginDimens.pageMargin)) {
        WebCard {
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
private fun SalaryCard(stats: MonthStats) {
    val c = OriginTheme.colors
    val s = stats.salary
    Column(Modifier.padding(horizontal = OriginDimens.pageMargin)) {
        WebCard {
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
private fun MoneyGroup(
    label: String,
    value: String,
    showDivider: Boolean = false,
    deduct: Boolean = false,
) {
    val c = OriginTheme.colors
    Column(Modifier.fillMaxWidth()) {
        if (showDivider) {
            Spacer(Modifier.height(10.dp))
            WebDivider()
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
private fun MoneyRow(label: String, value: String, badge: String? = null, deduct: Boolean = false) {
    val c = OriginTheme.colors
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
                    .clip(RoundedCornerShape(OriginDimens.subRadius))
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
private fun SummaryTile(label: String, value: String, modifier: Modifier = Modifier, bg: Color) {
    val c = OriginTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(OriginDimens.controlRadius))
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
private fun DailyDetailCard(stats: MonthStats) {
    val c = OriginTheme.colors
    Column(Modifier.padding(horizontal = OriginDimens.pageMargin)) {
        WebCard {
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
                                    .clip(RoundedCornerShape(OriginDimens.subRadius))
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
                                val tier = when {
                                    day.pay <= 0.0 -> 1
                                    maxPay <= minPay -> 2
                                    (day.pay - minPay) / (maxPay - minPay) >= 2.0 / 3.0 -> 3
                                    (day.pay - minPay) / (maxPay - minPay) >= 1.0 / 3.0 -> 2
                                    else -> 1
                                }
                                val payBg = when (tier) {
                                    3 -> Color(0xFFFFE0A8)
                                    2 -> Color(0xFFDDF3E4)
                                    else -> Color(0xFFE9EFF2)
                                }
                                val payInk = when (tier) {
                                    3 -> Color(0xFF7A4400)
                                    2 -> Color(0xFF2C6A41)
                                    else -> Color(0xFF4E6470)
                                }
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(payBg)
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
                                        color = payInk,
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

@Composable
private fun DayEditorDialog(
    memberName: String,
    date: String,
    existing: DayOverride?,
    templateShift: ShiftType?,
    todos: List<com.huawenda.shift.domain.model.Todo>,
    onDismiss: () -> Unit,
    onRestore: () -> Unit,
    onSave: (DayRecordInput) -> Unit,
    onAddTodo: (String) -> Unit,
    onToggleTodo: (String) -> Unit,
    onRemoveTodo: (String) -> Unit,
) {
    val c = OriginTheme.colors
    var shift by remember { mutableStateOf(existing?.shift ?: templateShift ?: ShiftType.DAY) }
    // 加班小时以文本保存，支持直接键入；“2”“3.5”这类纯数值在失焦/保存时按规则归一化（0.5h 步进、封顶 24h）
    var overtimeText by remember {
        mutableStateOf(
            existing?.overtimeHours?.takeIf { it > 0 }
                ?.let { OvertimeRules.formatOvertimeHours(it).removeSuffix("h") }
                ?: "",
        )
    }
    val overtime = OvertimeRules.normalizeOvertimeHours(overtimeText)
    var isLegal by remember { mutableStateOf(existing?.isLegal == true) }
    var leaveDuration by remember { mutableStateOf(existing?.leaveDuration ?: LeaveDuration.FULL) }
    // 0 = 班次，1 = 待办（待办改动立即生效，不走保存）
    var tab by remember { mutableStateOf(0) }
    var todoText by remember { mutableStateOf("") }
    val canOt = OvertimeRules.canRecordOvertime(shift)
    val canLegal = OvertimeRules.canMarkLegal(shift)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        // 必须在 Dialog 内容内部取 FocusManager，才能清掉该弹窗窗口内的输入焦点
        val focusManager = LocalFocusManager.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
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
                                "${date.substring(5, 7)}/${date.substring(8, 10)} · 周${DateUtils.weekdayLabel(date)} · 默认 ${templateShift?.label ?: "-"}",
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
                    WebSegmented(
                        options = listOf("班次", if (todos.isNotEmpty()) "待办 ${todos.size}" else "待办"),
                        selectedIndex = tab,
                        onSelect = { tab = it },
                        fillWidth = true,
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                    ) {
                        if (tab == 1) {
                            // 待办页：当天待办清单 + 新增（立即生效）
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                WebTextField(
                                    value = todoText,
                                    onValueChange = { if (it.length <= TodoRules.MAX_TODO_TEXT) todoText = it },
                                    modifier = Modifier.weight(1f),
                                    placeholder = "写点什么…",
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = {
                                        if (todoText.isNotBlank()) { onAddTodo(todoText); todoText = "" }
                                    }),
                                )
                                Spacer(Modifier.width(8.dp))
                                WebButton(
                                    text = "添加",
                                    onClick = { if (todoText.isNotBlank()) { onAddTodo(todoText); todoText = "" } },
                                    enabled = todoText.isNotBlank(),
                                    kind = WebButtonKind.Primary,
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            if (todos.isEmpty()) {
                                WebEmptyBox("这一天还没有待办。")
                            } else {
                                todos.forEach { todo ->
                                    TodoRow(todo = todo, onToggle = onToggleTodo, onRemove = onRemoveTodo)
                                }
                            }
                        } else {
                        // 班次 3×2
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ShiftType.ALL.chunked(3).forEach { rowShifts ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rowShifts.forEach { s ->
                                        val selected = s == shift
                                        val tone = shiftTone(s)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .clip(RoundedCornerShape(OriginDimens.controlRadius))
                                                .background(tone.bg)
                                                .clickable {
                                                    shift = s
                                                    if (!OvertimeRules.canRecordOvertime(s)) overtimeText = ""
                                                    if (!OvertimeRules.canMarkLegal(s)) isLegal = false
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                s.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = tone.ink,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            )
                                            if (selected) {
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

                        Spacer(Modifier.height(12.dp))
                        // 加班 tile（平铺色块）：无论是否可记加班、是否有候选/输入框，
                        // 与法定节假日、事假时长瓦片统一固定 54dp 高
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.surfaceSelected)
                                .padding(horizontal = 12.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (canOt) 4.dp else 0.dp),
                            ) {
                                Text(
                                    "加班",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.textPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                if (!canOt) {
                                    Text(
                                        "${shift.label}不记加班",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.textSecondary,
                                    )
                                } else {
                                    // 候选按钮与输入框同处一行、等宽、同字号
                                    val presets = OvertimeRules.getOvertimePresets(shift, isLegal)
                                    presets.forEach { p ->
                                        val selected = overtimeText.isNotBlank() && overtime == p
                                        Box(
                                            modifier = Modifier
                                                // 加班最大 24h（xx.x），52dp 足够放下「11.5h」，无需均分整行
                                                .width(52.dp)
                                                .height(32.dp)
                                                .clip(RoundedCornerShape(OriginDimens.controlRadius))
                                                .background(if (selected) c.brandContainer else c.surface)
                                                .border(
                                                    width = if (selected) 1.dp else 0.5.dp,
                                                    color = if (selected) c.brand else c.divider,
                                                    shape = RoundedCornerShape(OriginDimens.controlRadius),
                                                )
                                                .clickable {
                                                    overtimeText = if (selected) {
                                                        ""
                                                    } else {
                                                        OvertimeRules.formatOvertimeHours(p).removeSuffix("h")
                                                    }
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                OvertimeRules.formatOvertimeHours(p),
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontSize = 13.sp,
                                                    lineHeight = 16.sp,
                                                ),
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                color = if (selected) c.brand else c.textPrimary,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                    OvertimeInputField(
                                        value = overtimeText,
                                        onValueChange = { raw -> overtimeText = raw },
                                        onBlur = {
                                            overtimeText = if (overtime > 0) {
                                                OvertimeRules.formatOvertimeHours(overtime).removeSuffix("h")
                                            } else {
                                                ""
                                            }
                                        },
                                        modifier = Modifier.width(52.dp),
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        // 法定节假日 tile：单行设置块
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.surfaceSelected)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "法定节假日",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (canLegal) c.textPrimary else c.textDisabled,
                                modifier = Modifier.weight(1f),
                            )
                            WebSegmented(
                                options = listOf("否", "是"),
                                selectedIndex = if (isLegal) 1 else 0,
                                onSelect = { if (canLegal) isLegal = it == 1 },
                            )
                        }

                        if (shift == ShiftType.LEAVE) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(c.surfaceSelected)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("事假时长", style = MaterialTheme.typography.titleSmall, color = c.textPrimary, modifier = Modifier.weight(1f))
                                WebSegmented(
                                    options = listOf("半天 4h", "一天 8h"),
                                    selectedIndex = if (leaveDuration == LeaveDuration.HALF) 0 else 1,
                                    onSelect = { leaveDuration = if (it == 0) LeaveDuration.HALF else LeaveDuration.FULL },
                                )
                            }
                        }
                        }
                    }
                    WebDivider()
                    Column(Modifier.fillMaxWidth().background(c.surfaceContainer).padding(16.dp)) {
                        if (tab == 1) {
                            WebButton(
                                text = "完成",
                                onClick = onDismiss,
                                modifier = Modifier.fillMaxWidth().height(38.dp),
                            )
                        } else {
                            WebButton(
                                text = "保存",
                                onClick = {
                                    onSave(
                                        DayRecordInput(
                                            shift = shift,
                                            overtimeHours = if (canOt && overtime > 0) overtime else null,
                                            isLegal = if (canLegal && isLegal) true else null,
                                            leaveDuration = if (shift == ShiftType.LEAVE) leaveDuration else null,
                                        ),
                                    )
                                },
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
}

/** 加班小时输入框：基于统一 TextFieldCore，白底小输入框 + 右侧「h」单位，获焦描品牌边并全选便于直接改写。 */
@Composable
private fun OvertimeInputField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onBlur: () -> Unit = {},
) {
    val c = OriginTheme.colors
    var focused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(OriginDimens.controlRadius)
    val valueStyle = MaterialTheme.typography.titleSmall.copy(
        fontSize = 13.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
        color = c.textPrimary,
        textAlign = TextAlign.End,
    )
    Row(
        modifier = modifier
            .height(32.dp)
            .clip(shape)
            .background(c.surface)
            .border(if (focused) 1.dp else 0.5.dp, if (focused) c.brand else c.divider, shape)
            // 整块（含「h」与内边距）都能点击聚焦
            .clickable(interactionSource = interaction, indication = null) { focusRequester.requestFocus() }
            // 52dp 窄框：左右只留 6dp，保证「11.5」+「h」完整显示不被裁掉
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextFieldCore(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            textStyle = valueStyle,
            cursorColor = c.brand,
            placeholder = "0",
            placeholderStyle = valueStyle.copy(color = c.textTertiary),
            placeholderColor = c.textTertiary,
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                imeAction = ImeAction.Done,
            ),
            selectAllOnFocus = true,
            sanitize = ::sanitizeOvertimeInput,
            onFocusLost = onBlur,
            onFocusChange = { focused = it },
            focusRequester = focusRequester,
            contentAlignment = Alignment.CenterEnd,
        )
        Spacer(Modifier.width(1.dp))
        Text(
            "h",
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp, lineHeight = 16.sp),
            fontWeight = FontWeight.Medium,
            color = c.textSecondary,
        )
    }
}

/** 加班输入框清洗：最多两位整数 + 一位小数，只保留数字与第一个小数点。 */
private fun sanitizeOvertimeInput(raw: String): String {
    val out = StringBuilder()
    var hasDot = false
    var intDigits = 0
    var fracDigits = 0
    for (ch in raw) {
        when {
            ch.isDigit() && !hasDot && intDigits < 2 -> {
                out.append(ch)
                intDigits++
            }
            ch.isDigit() && hasDot && fracDigits < 1 -> {
                out.append(ch)
                fracDigits++
            }
            ch == '.' && !hasDot -> {
                hasDot = true
                out.append(ch)
            }
        }
    }
    return out.toString()
}
