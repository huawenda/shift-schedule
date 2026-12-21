package com.huawenda.shift.ui.overview

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huawenda.shift.data.io.FileIo
import com.huawenda.shift.domain.backup.BackupCodec
import com.huawenda.shift.domain.backup.BackupParseException
import com.huawenda.shift.domain.date.DateUtils
import com.huawenda.shift.domain.model.*
import com.huawenda.shift.domain.period.CalendarCell
import com.huawenda.shift.domain.period.MonthKey
import com.huawenda.shift.domain.period.Period
import com.huawenda.shift.domain.period.Periods
import com.huawenda.shift.domain.roster.RosterCommands
import com.huawenda.shift.domain.roster.RosterQueries
import com.huawenda.shift.domain.rules.LeaveDuration
import com.huawenda.shift.domain.rules.LeaveRules
import com.huawenda.shift.domain.rules.OVERTIME_STEP
import com.huawenda.shift.domain.rules.OvertimeRules
import com.huawenda.shift.domain.shift.CurrentShift
import com.huawenda.shift.domain.shift.ShiftWindow
import com.huawenda.shift.domain.stats.MonthStats
import com.huawenda.shift.domain.stats.StatsCalculator
import com.huawenda.shift.ui.AppViewModel
import com.huawenda.shift.ui.components.*
import com.huawenda.shift.ui.theme.DarkColors
import com.huawenda.shift.ui.theme.OriginDimens
import com.huawenda.shift.ui.theme.OriginTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewScreen(vm: AppViewModel) {
    val c = OriginTheme.colors
    val roster by vm.roster.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var monthKey by remember { mutableStateOf(Periods.currentMonthKey()) }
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

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val text = BackupCodec.backupText(roster)
                    FileIo.writeText(context.contentResolver, uri, text)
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

    Box(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            OriginTopBar(
                title = "月度概览",
                actions = {
                    CircleIconButton(Icons.Filled.Share, "导出备份", onClick = {
                        exportLauncher.launch(BackupCodec.buildBackupFileName(LocalDateTime.now()))
                    })
                    Spacer(Modifier.width(8.dp))
                    CircleIconButton(Icons.Filled.Refresh, "导入备份", onClick = {
                        importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    })
                },
            )
            MonthNavRow(
                monthKey = monthKey,
                isCurrent = Periods.compareMonth(monthKey, Periods.currentMonthKey()) == 0,
                onPrev = { monthKey = Periods.shiftMonth(monthKey, -1) },
                onNext = { monthKey = Periods.shiftMonth(monthKey, 1) },
                onToday = { monthKey = Periods.currentMonthKey() },
            )
            if (self == null) {
                EmptyState("还没有设置本人", "请到「设置 → 个人资料」填写本人姓名与班序")
            } else {
                ValuePlaque(roster, self, period, monthStats, now)
                Spacer(Modifier.height(12.dp))
                MonthCalendarCard(
                    roster = roster,
                    self = self,
                    period = period,
                    monthKey = monthKey,
                    now = now,
                    onDayClick = { editorDate = it },
                )
                Spacer(Modifier.height(12.dp))
                TodoCard(
                    roster = roster,
                    period = period,
                    onAdd = { date, text -> vm.commit { RosterCommands.addTodo(it, date, text) } },
                    onToggle = { id -> vm.commit { RosterCommands.toggleTodo(it, id) } },
                    onRemove = { id -> vm.commit { RosterCommands.removeTodo(it, id) } },
                )
                if (monthStats != null) {
                    Spacer(Modifier.height(4.dp))
                    StatsSection(roster, monthStats)
                }
            }
        }

        if (notice != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (OriginTheme.colors == DarkColors) Color(0xFF2A2D33) else Color(0xFF1F2126),
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 24.dp, vertical = 16.dp),
            ) {
                Text(notice!!, color = Color.White, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
            }
        }

        if (editorDate != null && self != null) {
            val existing = RosterQueries.getDayRecord(roster, self.id, editorDate!!)
            DayEditorSheet(
                date = editorDate!!,
                existing = existing,
                templateShift = RosterQueries.getTemplateShift(roster, self, editorDate!!),
                onDismiss = { editorDate = null },
                onRestore = {
                    val d = editorDate!!
                    vm.commit { RosterCommands.restoreDay(it, self.id, d) }
                    editorDate = null
                },
                onSave = { input ->
                    val d = editorDate!!
                    vm.commit { RosterCommands.applyDayRecord(it, self.id, d, input) }
                    editorDate = null
                },
            )
        }

        pendingImport?.let { (incoming, message) ->
            AlertDialog(
                onDismissRequest = { pendingImport = null },
                title = { Text("确认导入备份？") },
                text = { Text(message) },
                confirmButton = {
                    TextButton(onClick = {
                        vm.replaceRoster(incoming)
                        pendingImport = null
                        notice = "导入成功：${incoming.members.size} 位成员、${incoming.overrides.size} 条记录、${incoming.todos.size} 条待办"
                    }) { Text("覆盖导入") }
                },
                dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("取消") } },
            )
        }
    }
}

@Composable
private fun MonthNavRow(monthKey: MonthKey, isCurrent: Boolean, onPrev: () -> Unit, onNext: () -> Unit, onToday: () -> Unit) {
    val c = OriginTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrev) { Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = "上一月", tint = c.textPrimary) }
        Text(
            Periods.formatMonthTitle(monthKey),
            style = MaterialTheme.typography.titleMedium,
            color = c.textPrimary,
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        IconButton(onClick = onNext) { Icon(Icons.Filled.KeyboardArrowRight, contentDescription = "下一月", tint = c.textPrimary) }
        if (!isCurrent) {
            Text(
                "回到本期",
                style = MaterialTheme.typography.labelLarge,
                color = c.brand,
                modifier = Modifier.padding(horizontal = 8.dp).clickable(onClick = onToday),
            )
        }
    }
}

@Composable
private fun ValuePlaque(roster: Roster, self: Member, period: Period, stats: MonthStats?, now: LocalDateTime) {
    val c = OriginTheme.colors
    val darkBg = Color(0xFF0E2228)
    val onDark = Color(0xFFE9F2F4)
    val muted = Color(0xFFA3B7BC)
    val accent = Color(0xFF7FD2E2)
    val current = CurrentShift.currentWindow(roster, self, now)
    val next = CurrentShift.nextWindow(roster, self, now)
    val working = current ?: next
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = OriginDimens.pageMargin),
        shape = RoundedCornerShape(24.dp),
        color = darkBg,
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(if (current != null) "正在进行" else "下一班", style = MaterialTheme.typography.labelMedium, color = muted)
                    Spacer(Modifier.height(4.dp))
                    if (working != null) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(working.shift.label, style = MaterialTheme.typography.displayMedium, color = onDark)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (current != null) "${working.end.format(HM)} 下班" else "${working.date.takeLast(5).replace('-', '/')} ${working.start.format(HM)} 上班",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }
                        val ref = if (current != null) current.end else working.start
                        val minutes = java.time.Duration.between(now, ref).toMinutes().coerceAtLeast(0)
                        Text(
                            (if (current != null) "距下班 " else "距上班 ") + "${minutes / 60} 小时 ${minutes % 60} 分",
                            style = MaterialTheme.typography.bodyMedium,
                            color = muted,
                        )
                    } else {
                        Text("近期没有排班", style = MaterialTheme.typography.titleLarge, color = onDark)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    val today = now.toLocalDate()
                    Text("${today.monthValue}月${today.dayOfMonth}日 周${DateUtils.weekdayLabel(DateUtils.formatDateKey(today))}", style = MaterialTheme.typography.labelLarge, color = onDark)
                    Text("${period.startDate.takeLast(5).replace('-', '/')} – ${period.endDate.takeLast(5).replace('-', '/')}", style = MaterialTheme.typography.labelMedium, color = muted)
                }
            }
            Spacer(Modifier.height(14.dp))
            val cells = listOf(
                "白班" to stats?.days?.day, "夜班" to stats?.days?.night, "休息" to stats?.days?.rest,
                "白特" to stats?.days?.daySpecial, "夜特" to stats?.days?.nightSpecial, "法定" to stats?.days?.legal,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                cells.forEach { (label, value) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(fmtDays(value ?: 0.0), style = MaterialTheme.typography.titleMedium, color = onDark, fontWeight = FontWeight.SemiBold)
                        Text(label, style = MaterialTheme.typography.labelSmall, color = muted)
                    }
                }
            }
        }
    }
}

private val HM = DateTimeFormatter.ofPattern("HH:mm")

private fun fmtDays(v: Double): String = if (v == Math.floor(v)) v.toInt().toString() else v.toString()

@Composable
private fun MonthCalendarCard(
    roster: Roster,
    self: Member,
    period: Period,
    monthKey: MonthKey,
    now: LocalDateTime,
    onDayClick: (String) -> Unit,
) {
    val c = OriginTheme.colors
    val grid = remember(period) { Periods.buildCalendarGrid(period) }
    val recordMap = remember(roster) { RosterQueries.getRecordMap(roster) }
    val overrideMap = remember(roster) { RosterQueries.getOverrideMap(roster) }
    val todoDates = remember(roster) { roster.todos.filter { !it.done }.map { it.date }.toSet() }
    val todayKey = DateUtils.formatDateKey(now.toLocalDate())

    SectionCard {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth()) {
                listOf("日", "一", "二", "三", "四", "五", "六").forEach { w ->
                    Text(w, style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
            Spacer(Modifier.height(4.dp))
            grid.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    week.forEach { cell ->
                        CalendarDayCell(
                            cell = cell,
                            shift = if (cell.inPeriod) RosterQueries.getEffectiveShift(roster, self, cell.date, overrideMap) else null,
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
    shift: ShiftType?,
    record: DayOverride?,
    hasTodo: Boolean,
    isToday: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = OriginTheme.colors
    val tone = shift?.let { shiftTone(it) }
    Column(
        modifier = modifier
            .padding(2.dp)
            .alpha(if (cell.inPeriod) 1f else 0.35f)
            .clip(RoundedCornerShape(10.dp))
            .then(if (isToday) Modifier.border(1.dp, c.brand, RoundedCornerShape(10.dp)) else Modifier)
            .clickable(enabled = cell.inPeriod, onClick = onClick)
            .padding(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(16.dp)) {
            Text(
                DateUtils.formatDayNumber(cell.date),
                style = MaterialTheme.typography.labelMedium,
                color = if (isToday) c.brand else c.textPrimary,
                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            )
            if (record?.isLegal == true) {
                Text("法", style = MaterialTheme.typography.labelSmall, color = Color(0xFFB45309), fontSize = 9.sp, modifier = Modifier.padding(start = 1.dp))
            }
            if ((record?.overtimeHours ?: 0.0) > 0) {
                Box(Modifier.padding(start = 2.dp).size(5.dp).clip(CircleShape).background(Color(0xFFE08A1E)))
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tone?.bg ?: Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            if (shift != null && cell.inPeriod) {
                Text(shift.short, style = MaterialTheme.typography.titleSmall, color = tone!!.ink, fontWeight = FontWeight.SemiBold)
            }
        }
        Box(Modifier.height(12.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (hasTodo && cell.inPeriod) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(Color(0xFFE08A1E)))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayEditorSheet(
    date: String,
    existing: DayOverride?,
    templateShift: ShiftType?,
    onDismiss: () -> Unit,
    onRestore: () -> Unit,
    onSave: (DayRecordInput) -> Unit,
) {
    val c = OriginTheme.colors
    var shift by remember { mutableStateOf(existing?.shift ?: templateShift ?: ShiftType.DAY) }
    var overtime by remember { mutableStateOf(existing?.overtimeHours ?: 0.0) }
    var isLegal by remember { mutableStateOf(existing?.isLegal == true) }
    var leaveDuration by remember { mutableStateOf(existing?.leaveDuration ?: LeaveDuration.FULL) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text(
                "${date.substring(5, 7)}月${date.substring(8, 10)}日 周${DateUtils.weekdayLabel(date)}",
                style = MaterialTheme.typography.titleLarge,
                color = c.textPrimary,
            )
            Spacer(Modifier.height(12.dp))
            Text("班次", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ShiftType.ALL.chunked(3).forEach { rowShifts ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowShifts.forEach { s ->
                            val selected = s == shift
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(shiftTone(s).bg)
                                    .then(if (selected) Modifier.border(2.dp, c.brand, RoundedCornerShape(12.dp)) else Modifier)
                                    .clickable {
                                        shift = s
                                        if (!OvertimeRules.canRecordOvertime(s)) overtime = 0.0
                                        if (!OvertimeRules.canMarkLegal(s)) isLegal = false
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(s.label, style = MaterialTheme.typography.titleSmall, color = shiftTone(s).ink, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            val canOt = OvertimeRules.canRecordOvertime(shift)
            Text("加班（小时）", style = MaterialTheme.typography.labelMedium, color = if (canOt) c.textSecondary else c.textDisabled)
            Spacer(Modifier.height(6.dp))
            if (!canOt) {
                Text("${shift.label}不记加班", style = MaterialTheme.typography.bodyMedium, color = c.textDisabled)
            } else {
                val presets = OvertimeRules.getOvertimePresets(shift, isLegal)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEach { p ->
                        val selected = overtime == p
                        Surface(
                            onClick = { overtime = if (selected) 0.0 else p },
                            shape = RoundedCornerShape(50),
                            color = if (selected) c.brandContainer else c.surfaceContainer,
                        ) {
                            Text(
                                OvertimeRules.formatOvertimeHours(p),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) c.brand else c.textPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(onClick = { overtime = OvertimeRules.normalizeOvertimeHours(overtime - OVERTIME_STEP) }, shape = CircleShape, color = c.surfaceContainer, modifier = Modifier.size(40.dp)) {
                        Box(contentAlignment = Alignment.Center) { Text("−", style = MaterialTheme.typography.titleLarge, color = c.textPrimary) }
                    }
                    Text(
                        OvertimeRules.formatOvertimeHours(overtime),
                        style = MaterialTheme.typography.titleLarge,
                        color = c.textPrimary,
                        modifier = Modifier.width(72.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    Surface(onClick = { overtime = OvertimeRules.normalizeOvertimeHours(overtime + OVERTIME_STEP) }, shape = CircleShape, color = c.surfaceContainer, modifier = Modifier.size(40.dp)) {
                        Box(contentAlignment = Alignment.Center) { Text("+", style = MaterialTheme.typography.titleLarge, color = c.textPrimary) }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            val canLegal = OvertimeRules.canMarkLegal(shift)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("法定节假日", style = MaterialTheme.typography.titleSmall, color = if (canLegal) c.textPrimary else c.textDisabled, modifier = Modifier.weight(1f))
                SegmentedTabs(
                    options = listOf("否", "是"),
                    selectedIndex = if (isLegal) 1 else 0,
                    onSelect = { if (canLegal) isLegal = it == 1 },
                    modifier = Modifier.width(120.dp),
                )
            }

            if (shift == ShiftType.LEAVE) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("事假时长", style = MaterialTheme.typography.titleSmall, color = c.textPrimary, modifier = Modifier.weight(1f))
                    SegmentedTabs(
                        options = listOf("半天 4h", "一天 8h"),
                        selectedIndex = if (leaveDuration == LeaveDuration.HALF) 0 else 1,
                        onSelect = { leaveDuration = if (it == 0) LeaveDuration.HALF else LeaveDuration.FULL },
                        modifier = Modifier.width(170.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text("事假不记加班与法定，扣款按 ${LeaveRules.leaveHoursOf(leaveDuration)}h 计算", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            }

            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (existing != null) {
                    TextButton(onClick = onRestore) { Text("恢复默认", color = c.danger) }
                }
                Spacer(Modifier.weight(1f))
                OriginSecondaryButton("取消", onClick = onDismiss)
                OriginPrimaryButton("保存", onClick = {
                    onSave(
                        DayRecordInput(
                            shift = shift,
                            overtimeHours = if (canOt && overtime > 0) overtime else null,
                            isLegal = if (canLegal && isLegal) true else null,
                            leaveDuration = if (shift == ShiftType.LEAVE) leaveDuration else null,
                        )
                    )
                })
            }
        }
    }
}

@Composable
private fun TodoCard(
    roster: Roster,
    period: Period,
    onAdd: (String, String) -> Unit,
    onToggle: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    val c = OriginTheme.colors
    val dateSet = remember(period) { period.dates.toSet() }
    val todos = remember(roster, period) { TodoRules.groupTodosByDate(roster.todos.filter { it.date in dateSet }) }
    var input by remember { mutableStateOf("") }
    val defaultDate = if (DateUtils.todayKey() in dateSet) DateUtils.todayKey() else period.dates.first()

    SectionTitle("本月待办")
    SectionCard {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            if (todos.isEmpty()) {
                Text("本月还没有待办", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.padding(vertical = 8.dp))
            }
            todos.forEach { group ->
                Text(
                    "${group.date.substring(5, 7)}月${group.date.substring(8, 10)}日 周${DateUtils.weekdayLabel(group.date)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textSecondary,
                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                )
                group.todos.forEach { todo ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Checkbox(
                            checked = todo.done,
                            onCheckedChange = { onToggle(todo.id) },
                            colors = CheckboxDefaults.colors(checkedColor = c.brand, uncheckedColor = c.textTertiary),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(todoToneBg(todo.tone))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                todo.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (todo.done) c.textTertiary else c.textPrimary,
                                textDecoration = if (todo.done) TextDecoration.LineThrough else null,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { onRemove(todo.id) }) {
                            Icon(Icons.Filled.Close, contentDescription = "删除待办", tint = c.textTertiary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { if (it.length <= TodoRules.MAX_TODO_TEXT) input = it },
                    placeholder = { Text("添加待办（记在今天）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (input.isNotBlank()) { onAdd(defaultDate, input); input = "" }
                    }),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = {
                    if (input.isNotBlank()) { onAdd(defaultDate, input); input = "" }
                }) {
                    Icon(Icons.Filled.Add, contentDescription = "添加待办", tint = c.brand)
                }
            }
        }
    }
}

private fun todoToneBg(tone: Int): Color = when (tone) {
    1 -> Color(0xFFFFF3CF)
    2 -> Color(0xFFFFE4E6)
    3 -> Color(0xFFE3F2FD)
    4 -> Color(0xFFE6F7EC)
    5 -> Color(0xFFF1EAFF)
    else -> Color(0xFFFFE8D6)
}

@Composable
private fun StatsSection(roster: Roster, stats: MonthStats) {
    val c = OriginTheme.colors
    SectionTitle("本月统计")

    // 1. 本月概览：六格天数 + 加班合计
    SectionCard {
        Column(Modifier.padding(16.dp)) {
            Text("本月概览", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            Spacer(Modifier.height(10.dp))
            val cells = listOf(
                Triple("白班", stats.days.day, stats.overtimeByGroup["白班"] ?: 0.0),
                Triple("夜班", stats.days.night, stats.overtimeByGroup["夜班"] ?: 0.0),
                Triple("休息", stats.days.rest, 0.0),
                Triple("特勤", stats.days.daySpecial + stats.days.nightSpecial, (stats.overtimeByGroup["白特"] ?: 0.0) + (stats.overtimeByGroup["夜特"] ?: 0.0)),
                Triple("事假", stats.days.leave, stats.leave.hours),
                Triple("法定", stats.days.legal, stats.overtimeByGroup["法定"] ?: 0.0),
            )
            cells.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (label, days, extra) ->
                        Surface(shape = RoundedCornerShape(12.dp), color = c.surfaceContainer, modifier = Modifier.weight(1f)) {
                            Column(Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(fmtDays(days), style = MaterialTheme.typography.titleLarge, color = c.textPrimary, fontWeight = FontWeight.SemiBold)
                                    Text(" 天", style = MaterialTheme.typography.labelSmall, color = c.textSecondary, modifier = Modifier.padding(bottom = 3.dp))
                                }
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
                                    if (extra > 0) {
                                        Text(
                                            if (label == "事假") OvertimeRules.formatOvertimeHours(extra) else formatHours(extra),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (label == "事假") c.textSecondary else Color(0xFFB45309),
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

    Spacer(Modifier.height(12.dp))
    // 2. 加班分布
    val bars = buildList {
        add("白班" to (stats.overtimeByGroup["白班"] ?: 0.0))
        add("夜班" to (stats.overtimeByGroup["夜班"] ?: 0.0))
        add("白特" to (stats.overtimeByGroup["白特"] ?: 0.0))
        add("夜特" to (stats.overtimeByGroup["夜特"] ?: 0.0))
        val legal = stats.overtimeByGroup["法定"] ?: 0.0
        if (legal > 0) add("法定" to legal)
    }
    val maxBar = bars.maxOfOrNull { it.second } ?: 0.0
    SectionCard {
        Column(Modifier.padding(16.dp)) {
            Text("加班分布", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().height(120.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceEvenly) {
                bars.forEach { (label, value) ->
                    val shift = ShiftType.fromLabel(label)
                    val barColor = when (shift) {
                        ShiftType.DAY -> Color(0xFF8FD0F0)
                        ShiftType.NIGHT -> Color(0xFF1E3A5F)
                        ShiftType.DAY_SPECIAL -> Color(0xFFF5C56B)
                        ShiftType.NIGHT_SPECIAL -> Color(0xFFF0A56A)
                        else -> Color(0xFFFF4C4D)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (value > 0) formatHours(value) else "", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                        Spacer(Modifier.height(4.dp))
                        val h = if (maxBar > 0) (72.0 * value / maxBar).dp else 0.dp
                        Box(Modifier.width(24.dp).height(if (h < 3.dp) 3.dp else h).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)).background(barColor))
                        Spacer(Modifier.height(6.dp))
                        Text(label, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    }
                }
            }
        }
    }

    Spacer(Modifier.height(12.dp))
    // 3. 薪资计算
    val s = stats.salary
    SectionCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("薪资计算", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            if (!s.hasBase) {
                Text("还没填基本工资，加班费与事假扣款暂时算不出来；请到「设置 → 个人资料」填写薪资。", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            }
            SalaryLine("基本项", "${SalaryRules.formatMoney(s.fixedTotal)}", bold = true, c = c)
            SalaryLine("· 基本工资 ${SalaryRules.formatMoney(s.base)}", "", c = c, faint = true)
            SalaryLine("· 绩效津贴 ${SalaryRules.formatMoney(s.performance)}", "", c = c, faint = true)
            SalaryLine("· 岗位津贴 ${SalaryRules.formatMoney(s.position)}", "", c = c, faint = true)
            SalaryLine("加班工资", SalaryRules.formatMoney(s.overtimePay), bold = true, c = c)
            SalaryLine("· 平日加班 ${SalaryRules.formatMoney(s.weekdayPay)}", "", c = c, faint = true)
            SalaryLine("· 特勤加班 ${SalaryRules.formatMoney(s.specialPay)}", "", c = c, faint = true)
            SalaryLine("· 法定加班 ${SalaryRules.formatMoney(s.legalPay)}", "", c = c, faint = true)
            SalaryLine("· 夜班津贴 ${SalaryRules.formatMoney(s.nightAllowance)}（${s.nightDays} 天 × $15）", "", c = c, faint = true)
            SalaryLine("扣款项", "-${SalaryRules.formatMoney(s.socialFund + s.leaveDeduction)}", bold = true, color = c.danger, c = c)
            SalaryLine("· 社保公积金 ${SalaryRules.formatMoney(s.socialFund)}", "", c = c, faint = true)
            if (s.leaveHours > 0) SalaryLine("· 事假扣款 ${SalaryRules.formatMoney(s.leaveDeduction)}（${s.leaveHours}h）", "", c = c, faint = true)
            RowDivider(indent = 0.dp)
            SalaryLine("应发", SalaryRules.formatMoney(s.gross), bold = true, c = c)
            SalaryLine("实发", SalaryRules.formatMoney(s.net), bold = true, big = true, c = c)
            Text("时薪约 ${SalaryRules.formatMoney(s.hourlyWage)} 元（基本工资 ÷ 21.75 ÷ 8）", style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
        }
    }

    Spacer(Modifier.height(12.dp))
    // 4. 每日明细
    SectionCard {
        Column(Modifier.padding(16.dp)) {
            Text("每日明细", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            Spacer(Modifier.height(8.dp))
            if (stats.overtimeDays.isEmpty()) {
                Text("本月没有加班记录", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            } else {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text("日期 / 班次", style = MaterialTheme.typography.labelSmall, color = c.textSecondary, modifier = Modifier.weight(1.4f))
                    Text("加班", style = MaterialTheme.typography.labelSmall, color = c.textSecondary, modifier = Modifier.weight(0.8f))
                    Text("加班费", style = MaterialTheme.typography.labelSmall, color = c.textSecondary, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                }
                RowDivider(indent = 0.dp)
                stats.overtimeDays.forEach { day ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${DateUtils.formatMonthDay(day.date)} ${day.shift.label}", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary, modifier = Modifier.weight(1.4f))
                        Text(OvertimeRules.formatOvertimeHours(day.hours), style = MaterialTheme.typography.bodyMedium, color = Color(0xFFB45309), modifier = Modifier.weight(0.8f))
                        Text("¥${SalaryRules.formatMoney(day.pay)}", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                    }
                }
                RowDivider(indent = 0.dp)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text("合计 ${formatHours(stats.overtime.total)}", style = MaterialTheme.typography.titleSmall, color = c.textPrimary, modifier = Modifier.weight(1.4f))
                    Text("", modifier = Modifier.weight(0.8f))
                    Text("¥${SalaryRules.formatMoney(s.overtimePay)}", style = MaterialTheme.typography.titleSmall, color = c.textPrimary, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                }
            }
        }
    }
}

@Composable
private fun SalaryLine(label: String, value: String, bold: Boolean = false, big: Boolean = false, faint: Boolean = false, color: Color? = null, c: com.huawenda.shift.ui.theme.OriginColors) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = if (big) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            color = if (faint) c.textSecondary else c.textPrimary,
            fontWeight = if (bold || big) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        if (value.isNotEmpty()) {
            Text(
                value,
                style = if (big) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyMedium,
                color = color ?: c.textPrimary,
                fontWeight = if (bold || big) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
    }
}

private fun formatHours(v: Double): String {
    val s = if (v == Math.floor(v)) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
    return "${s}h"
}
