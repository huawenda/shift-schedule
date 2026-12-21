package com.huawenda.shift.ui.settings

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huawenda.shift.data.io.FileIo
import com.huawenda.shift.domain.backup.BackupCodec
import com.huawenda.shift.domain.backup.BackupParseException
import com.huawenda.shift.domain.model.Roster
import com.huawenda.shift.domain.model.SalaryInput
import com.huawenda.shift.domain.model.SalaryRules
import com.huawenda.shift.domain.model.SalaryRules.SelfIdentity
import com.huawenda.shift.domain.pattern.Patterns
import com.huawenda.shift.domain.roster.RosterQueries
import com.huawenda.shift.domain.roster.SelfCommands
import com.huawenda.shift.domain.period.MonthKey
import com.huawenda.shift.ui.AppViewModel
import com.huawenda.shift.ui.components.BottomBarFadeScrim
import com.huawenda.shift.ui.components.WebButton
import com.huawenda.shift.ui.components.WebButtonKind
import com.huawenda.shift.ui.components.WebCard
import com.huawenda.shift.ui.components.WebDialog
import com.huawenda.shift.ui.components.WebDialogNotice
import com.huawenda.shift.ui.components.WebDivider
import com.huawenda.shift.ui.components.WebPageHead
import com.huawenda.shift.ui.components.WebSectionHeader
import com.huawenda.shift.ui.components.WebSegmented
import com.huawenda.shift.ui.components.WebSelectField
import com.huawenda.shift.ui.components.WebTextField
import com.huawenda.shift.ui.components.WebTopBar
import com.huawenda.shift.ui.components.floatingBottomBarInset
import com.huawenda.shift.ui.theme.OriginDimens
import com.huawenda.shift.ui.theme.OriginTheme
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/** 设置（复刻 Web 移动端）：标题右侧分段页签，下方按「人员配置 / 个人资料」切换。 */
@Composable
fun SettingsScreen(
    vm: AppViewModel,
    monthKey: MonthKey,
    onMonthChange: (MonthKey) -> Unit,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
) {
    val roster by vm.roster.collectAsState()
    val context = LocalContext.current
    val toast: (String) -> Unit = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    var page by rememberSaveable { mutableIntStateOf(0) }
    // 内容允许穿过悬浮底栏：底部留出足够内边距 + 渐隐遮罩
    val barInset = floatingBottomBarInset()

    Box(Modifier.fillMaxSize().background(OriginTheme.colors.canvas)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            WebTopBar(
                monthKey = monthKey,
                atCurrentMonth = com.huawenda.shift.domain.period.Periods.compareMonth(
                    monthKey,
                    com.huawenda.shift.domain.period.Periods.currentMonthKey(),
                ) == 0,
                onPrev = { onMonthChange(com.huawenda.shift.domain.period.Periods.shiftMonth(monthKey, -1)) },
                onNext = { onMonthChange(com.huawenda.shift.domain.period.Periods.shiftMonth(monthKey, 1)) },
                onToday = { onMonthChange(com.huawenda.shift.domain.period.Periods.currentMonthKey()) },
                darkTheme = darkTheme,
                onToggleTheme = onToggleTheme,
            )
            val pageHead: @Composable () -> Unit = {
                WebPageHead(
                    title = "设置",
                    meta = if (page == 0) "成员分组、名单与矩阵行顺序" else "本人与薪资、备份、清空数据",
                    trailing = {
                        WebSegmented(
                            options = listOf("人员配置", "个人资料"),
                            selectedIndex = page,
                            onSelect = { page = it },
                        )
                    },
                )
            }
            if (page == 1) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = OriginDimens.pageBottomPadding + barInset),
                ) {
                    pageHead()
                    ProfileTab(roster, vm, toast)
                }
            } else {
                // 人员配置页整页为 LazyColumn，成员卡才能用拖拽手柄排序
                PersonnelTab(roster, vm, toast, header = pageHead)
            }
        }
        // 底部渐隐：内容滚到悬浮底栏下方时在栏上沿渐隐到画布色
        BottomBarFadeScrim(Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun ProfileTab(roster: Roster, vm: AppViewModel, toast: (String) -> Unit) {
    val c = OriginTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val self = RosterQueries.getSelf(roster)
    val patternById = remember(roster.patterns) {
        Patterns.BUILTIN_PATTERNS.associate { it.id to it.id } + roster.patterns.associate { it.id to it.name }
    }
    val patternOptions = remember(roster.patterns) { patternById.values.toList() }
    val labelToId = remember(roster.patterns) { patternById.entries.associate { it.value to it.key } }
    val selfPatternLabel = self?.patternId?.let { patternById[it] } ?: "4F"

    // ── 本人 ──
    var name by remember(self?.id, self?.name) { mutableStateOf(self?.name ?: "") }
    var patternLabel by remember(self?.id, self?.patternId) { mutableStateOf(selfPatternLabel) }
    var position by remember(self?.id, self?.position) { mutableStateOf(self?.position ?: "") }
    var selfErrors by remember { mutableStateOf(emptyList<String>()) }
    var confirmSelf by remember { mutableStateOf<Pair<SelfIdentity, com.huawenda.shift.domain.roster.SelfImpact>?>(null) }

    WebSectionHeader(
        title = "本人",
        subtitle = self?.let { "本人 ${it.name} · ${patternById[it.patternId] ?: it.patternId}" },
    )
    Column(Modifier.padding(horizontal = OriginDimens.pageMargin)) {
        WebCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WebTextField(
                    value = name,
                    onValueChange = { if (it.length <= 12) name = it },
                    label = "姓名",
                    modifier = Modifier.fillMaxWidth(),
                )
                WebSelectField(
                    value = patternLabel,
                    options = patternOptions,
                    onSelect = { patternLabel = it },
                    label = "班序",
                    modifier = Modifier.fillMaxWidth(),
                )
                WebTextField(
                    value = position,
                    onValueChange = { if (it.length <= 12) position = it },
                    label = "岗位",
                    placeholder = "如 班长 / PNP",
                    modifier = Modifier.fillMaxWidth(),
                )
                selfErrors.forEach { Text(it, color = c.danger, style = MaterialTheme.typography.labelMedium) }
                WebButton("保存本人信息", onClick = {
                    selfErrors = emptyList()
                    val patternId = labelToId[patternLabel] ?: ""
                    val identity = SelfIdentity(name, patternId, position)
                    val errors = SelfCommands.validateSelf(roster, identity)
                    if (errors.isNotEmpty()) {
                        selfErrors = errors
                    } else {
                        val impact = SelfCommands.selfImpact(roster, identity)
                        if (impact.changed && self != null) confirmSelf = identity to impact else {
                            vm.applySelf(identity) { outcome ->
                                if (outcome.errors.isNotEmpty()) selfErrors = outcome.errors else toast("已保存本人信息")
                            }
                        }
                    }
                })
            }
        }
    }

    val pendingSelf = confirmSelf
    if (pendingSelf != null) {
        val (identity, impact) = pendingSelf
        WebDialog(
            title = "确认更换本人身份？",
            onDismiss = { confirmSelf = null },
            content = {
                WebDialogNotice(
                    "将清空本人名下的 ${impact.overrides} 条记录（其中加班 ${impact.overtime} 条、法定 ${impact.legal} 条）\n" +
                        "已填的 ${impact.salaryFilled} 项薪资将清零\n" +
                        "同事的记录不受影响",
                    danger = impact.overrides > 0 || impact.salaryFilled > 0,
                )
            },
            actions = {
                WebButton("取消", onClick = { confirmSelf = null }, modifier = Modifier.weight(1f).height(40.dp))
                WebButton("确认更换", onClick = {
                    vm.applySelf(identity) { outcome ->
                        if (outcome.errors.isNotEmpty()) selfErrors = outcome.errors else toast("已更新本人，清空 ${outcome.cleared} 条记录")
                    }
                    confirmSelf = null
                }, modifier = Modifier.weight(1f).height(40.dp), kind = WebButtonKind.Danger)
            },
        )
    }

    // ── 薪资 ──
    var base by remember(roster.profile?.salary?.baseSalary) { mutableStateOf(roster.profile?.salary?.baseSalary ?: "") }
    var perf by remember(roster.profile?.salary?.performanceAllowance) { mutableStateOf(roster.profile?.salary?.performanceAllowance ?: "") }
    var pos by remember(roster.profile?.salary?.positionAllowance) { mutableStateOf(roster.profile?.salary?.positionAllowance ?: "") }
    var fund by remember(roster.profile?.salary?.socialFund) { mutableStateOf(roster.profile?.salary?.socialFund ?: "") }

    WebSectionHeader(title = "薪资")
    Column(Modifier.padding(horizontal = OriginDimens.pageMargin)) {
        WebCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SalaryField("基本工资", base) { base = SalaryRules.sanitizeMoneyInput(it) }
                SalaryField("绩效津贴", perf) { perf = SalaryRules.sanitizeMoneyInput(it) }
                SalaryField("岗位津贴", pos) { pos = SalaryRules.sanitizeMoneyInput(it) }
                SalaryField("社保公积金", fund) { fund = SalaryRules.sanitizeMoneyInput(it) }
                WebButton("保存薪资", onClick = {
                    if (roster.profile == null) toast("请先保存本人信息") else {
                        vm.saveSalary(SalaryInput(base, perf, pos, fund))
                        toast("已保存薪资")
                    }
                })
            }
        }
    }

    // ── 外观 ──
    val themeMode by vm.themeMode.collectAsState()
    WebSectionHeader(title = "外观")
    Column(Modifier.padding(horizontal = OriginDimens.pageMargin)) {
        WebCard {
            WebSegmented(
                options = listOf("跟随系统", "浅色", "深色"),
                selectedIndex = when (themeMode) { "light" -> 1; "dark" -> 2; else -> 0 },
                onSelect = { vm.setThemeMode(listOf("system", "light", "dark")[it]) },
            )
        }
    }

    // ── 备份 ──
    var pendingImport by remember { mutableStateOf<Pair<Roster, String>?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) scope.launch {
            try {
                FileIo.writeText(context.contentResolver, uri, BackupCodec.backupText(roster))
                toast("已导出备份")
            } catch (e: Exception) { toast(e.message ?: "导出失败") }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            try {
                val text = FileIo.readText(context.contentResolver, uri)
                val result = BackupCodec.parseBackup(text)
                pendingImport = result.roster to "导入将覆盖现有数据：${result.memberCount} 位成员、${result.overrideCount} 条记录、${result.todoCount} 条待办" +
                    (if (result.droppedMembers.isNotEmpty()) "\n（${result.droppedMembers.joinToString("、")} 因数据异常未能恢复）" else "")
            } catch (e: BackupParseException) {
                toast(e.message ?: "导入失败")
            } catch (e: Exception) { toast(e.message ?: "导入失败") }
        }
    }

    WebSectionHeader(
        title = "备份",
        subtitle = "当前 ${roster.members.size} 位成员 · ${roster.overrides.size} 条改班记录",
    )
    Column(Modifier.padding(horizontal = OriginDimens.pageMargin)) {
        WebCard {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WebButton("导出备份", onClick = { exportLauncher.launch(BackupCodec.buildBackupFileName(LocalDateTime.now())) })
                WebButton("导入备份", onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) })
            }
        }
    }

    // ── 清空数据（输入「清空」二次确认） ──
    var clearInput by remember { mutableStateOf("") }
    WebSectionHeader(title = "清空数据")
    Column(Modifier.padding(horizontal = OriginDimens.pageMargin)) {
        WebCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WebTextField(
                    value = clearInput,
                    onValueChange = { clearInput = it },
                    placeholder = "输入「清空」以确认",
                    modifier = Modifier.weight(1f),
                )
                WebButton(
                    "清空全部数据",
                    onClick = {
                        vm.replaceRoster(Roster())
                        clearInput = ""
                        toast("已清空数据")
                    },
                    enabled = clearInput.trim() == "清空",
                    kind = WebButtonKind.Danger,
                )
            }
        }
    }

    // ── 关于 ──
    WebSectionHeader(title = "关于")
    Column(Modifier.padding(horizontal = OriginDimens.pageMargin)) {
        WebCard {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("昼夜", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                Text("版本 1.0.0", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = c.textSecondary)
                Text("本应用使用 vivo Sans 字体", style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
            }
        }
    }

    val incoming = pendingImport
    if (incoming != null) {
        val (target, message) = incoming
        WebDialog(
            title = "确认导入备份？",
            onDismiss = { pendingImport = null },
            content = {
                WebDialogNotice(message, danger = true)
            },
            actions = {
                WebButton("取消", onClick = { pendingImport = null }, modifier = Modifier.weight(1f).height(40.dp))
                WebButton("覆盖导入", onClick = {
                    vm.replaceRoster(target)
                    pendingImport = null
                    toast("导入成功：${target.members.size} 位成员、${target.overrides.size} 条记录")
                }, modifier = Modifier.weight(1f).height(40.dp), kind = WebButtonKind.Primary)
            },
        )
    }
}

@Composable
private fun SalaryField(label: String, value: String, onChange: (String) -> Unit) {
    WebTextField(
        value = value,
        onValueChange = onChange,
        label = label,
        placeholder = "0.00",
        suffix = "元",
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}
