package com.huawenda.shift.ui.overview

import com.huawenda.shift.ui.theme.AppMotion
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.huawenda.shift.data.io.FileIo
import com.huawenda.shift.domain.backup.BackupCodec
import com.huawenda.shift.domain.backup.BackupParseException
import com.huawenda.shift.domain.model.Roster
import com.huawenda.shift.domain.model.TodoRules
import com.huawenda.shift.domain.period.MonthKey
import com.huawenda.shift.domain.period.Periods
import com.huawenda.shift.domain.roster.RosterCommands
import com.huawenda.shift.domain.roster.RosterQueries
import com.huawenda.shift.domain.stats.MonthStats
import com.huawenda.shift.domain.stats.StatsCalculator
import com.huawenda.shift.ui.AppViewModel
import com.huawenda.shift.ui.components.AppButton
import com.huawenda.shift.ui.components.AppButtonKind
import com.huawenda.shift.ui.components.AppDialog
import com.huawenda.shift.ui.components.AppDialogNotice
import com.huawenda.shift.ui.components.AppEmptyBox
import com.huawenda.shift.ui.components.AppPageHead
import com.huawenda.shift.ui.components.AppTopBar
import com.huawenda.shift.ui.components.BottomBarBottomFade
import com.huawenda.shift.ui.components.floatingBottomBarInset
import com.huawenda.shift.ui.theme.AppDimens
import com.huawenda.shift.ui.theme.AppTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime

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

    Box(Modifier.fillMaxSize().background(AppTheme.colors.canvas)) {
        Column(Modifier.fillMaxSize()) {
            AppTopBar(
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
                    .padding(bottom = AppDimens.pageBottomPadding + barInset),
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
                AppPageHead(title = "月度概览", meta = meta)
                Spacer(Modifier.height(AppDimens.blockGap))

                if (self == null) {
                    Box(Modifier.padding(horizontal = AppDimens.pageMargin)) {
                        AppEmptyBox("还没有设置本人")
                    }
                } else {
                    ValuePlaque(roster, self, period, now)
                    Spacer(Modifier.height(AppDimens.blockGap))
                    MonthCalendar(
                        roster = roster,
                        self = self,
                        period = period,
                        now = now,
                        onDayClick = { editorDate = it },
                    )
                    Spacer(Modifier.height(AppDimens.blockGap))
                    TodoCard(
                        roster = roster,
                        period = period,
                        onToggle = { id -> vm.commit { RosterCommands.toggleTodo(it, id) } },
                    )
                    if (monthStats != null) {
                        Spacer(Modifier.height(AppDimens.blockGap))
                        StatsSection(monthStats)
                    }
                }
            }
        }

        // 底栏下方窄条渐隐：露在悬浮胶囊下面的内容渐隐到画布色
        BottomBarBottomFade(Modifier.align(Alignment.BottomCenter))

        // 提示条淡入淡出；退出期间用最后一次文案占位，避免消失瞬间闪空
        var lastNotice by remember { mutableStateOf("") }
        val currentNotice = notice
        LaunchedEffect(currentNotice) { if (currentNotice != null) lastNotice = currentNotice }
        AnimatedVisibility(
            visible = currentNotice != null,
            enter = fadeIn(AppMotion.fadeFast),
            exit = fadeOut(AppMotion.fadeFast),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = barInset + 8.dp),
                shadowElevation = 4.dp,
            ) {
                Text(lastNotice, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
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
            AppDialog(
                title = "确认导入备份？",
                onDismiss = { pendingImport = null },
                content = { AppDialogNotice(message, danger = true) },
                actions = {
                    AppButton("取消", onClick = { pendingImport = null }, modifier = Modifier.weight(1f).height(40.dp))
                    AppButton(
                        "覆盖导入",
                        onClick = {
                            vm.replaceRoster(incoming)
                            pendingImport = null
                            notice = "导入成功：${incoming.members.size} 位成员、${incoming.overrides.size} 条记录、${incoming.todos.size} 条待办"
                        },
                        modifier = Modifier.weight(1f).height(40.dp),
                        kind = AppButtonKind.Primary,
                    )
                },
            )
        }
    }
}

// ───────────────────────────── 值班牌 ─────────────────────────────
