package com.huawenda.shift

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.huawenda.shift.domain.period.MonthKey
import com.huawenda.shift.domain.period.Periods
import com.huawenda.shift.ui.AppViewModel
import com.huawenda.shift.ui.components.AppBottomBar
import com.huawenda.shift.ui.components.AppNavItem
import com.huawenda.shift.ui.components.AppButton
import com.huawenda.shift.ui.components.AppButtonKind
import com.huawenda.shift.ui.components.AppDialog
import com.huawenda.shift.ui.components.AppDialogNotice
import com.huawenda.shift.ui.matrix.MatrixScreen
import com.huawenda.shift.ui.overview.OverviewScreen
import com.huawenda.shift.ui.settings.SettingsScreen
import com.huawenda.shift.ui.theme.AppTheme
import com.huawenda.shift.ui.theme.ThemeMode
import com.huawenda.shift.ui.wizard.WizardScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: AppViewModel = viewModel(factory = AppViewModel.factory(application as ShiftApplication))
            val mode by vm.themeMode.collectAsState()
            val darkTheme = when (mode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            val focusManager = LocalFocusManager.current
            val context = LocalContext.current
            AppTheme(darkTheme = darkTheme) {
                val corrupt by vm.startupCorrupt.collectAsState()
                // 全局一次性提示（写盘失败等）
                LaunchedEffect(Unit) {
                    vm.messages.collect { message ->
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    }
                }
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        // 点击空白处收起键盘并清除输入框焦点
                        .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) },
                    color = AppTheme.colors.canvas,
                ) {
                    val loaded by vm.loaded.collectAsState()
                    val roster by vm.roster.collectAsState()
                    when {
                        !loaded -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                        roster.members.isEmpty() -> WizardScreen(vm)
                        else -> AppRoot(
                            vm = vm,
                            darkTheme = darkTheme,
                            onToggleTheme = { vm.setThemeMode(if (darkTheme) ThemeMode.LIGHT else ThemeMode.DARK) },
                        )
                    }
                }
                if (corrupt) {
                    AppDialog(
                        title = "本地数据读取失败",
                        onDismiss = { vm.dismissStartupCorrupt() },
                        content = {
                            AppDialogNotice(
                                "原有数据无法解析，已把原始内容另存一份。本次先以空记录启动；如之前导出过备份，可进入应用后到「设置 → 个人资料 → 备份」重新导入。",
                                danger = true,
                            )
                        },
                        actions = {
                            AppButton(
                                "知道了",
                                onClick = { vm.dismissStartupCorrupt() },
                                modifier = Modifier.weight(1f).height(40.dp),
                                kind = AppButtonKind.Primary,
                            )
                        },
                    )
                }
            }
        }
    }
}

/** 底部胶囊顺序与 Web 移动端一致：全员矩阵 / 月度概览 / 设置；默认落在月度概览。 */
private enum class MainTab(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    Matrix("全员矩阵", Icons.AutoMirrored.Outlined.List, Icons.AutoMirrored.Filled.List),
    Overview("月度概览", Icons.Outlined.DateRange, Icons.Filled.DateRange),
    Settings("设置", Icons.Outlined.Settings, Icons.Filled.Settings),
}

@Composable
private fun AppRoot(
    vm: AppViewModel,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(MainTab.Overview) }
    // 保存为 "YYYY-MM" 字符串，Activity 重建 / 旋转后仍停在原月份
    var monthText by rememberSaveable { mutableStateOf(Periods.monthKeyToString(Periods.currentMonthKey())) }
    val monthKey = remember(monthText) { Periods.parseMonthKey(monthText) ?: Periods.currentMonthKey() }

    Scaffold(
        containerColor = AppTheme.colors.canvas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            AppBottomBar(
                items = MainTab.entries.map { AppNavItem(it.label, it.icon, it.selectedIcon) },
                selectedIndex = MainTab.entries.indexOf(tab).coerceAtLeast(0),
                onSelect = { tab = MainTab.entries[it] },
            )
        },
    ) { inner ->
        // 概览页与设置页允许内容穿过悬浮底栏（页面自带底部渐隐遮罩）；矩阵页仍裁剪在底栏之上
        val contentBottom = if (tab == MainTab.Matrix) inner.calculateBottomPadding() else 0.dp
        Box(Modifier.fillMaxSize().padding(bottom = contentBottom)) {
            val onMonthChange: (MonthKey) -> Unit = { monthText = Periods.monthKeyToString(it) }
            when (tab) {
                MainTab.Matrix -> MatrixScreen(vm, monthKey, onMonthChange, darkTheme, onToggleTheme)
                MainTab.Overview -> OverviewScreen(vm, monthKey, onMonthChange, darkTheme, onToggleTheme)
                MainTab.Settings -> SettingsScreen(vm, monthKey, onMonthChange, darkTheme, onToggleTheme)
            }
        }
    }
}
