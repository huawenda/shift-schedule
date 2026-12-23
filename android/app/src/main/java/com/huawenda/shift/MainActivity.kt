package com.huawenda.shift

import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModelProvider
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
import com.huawenda.shift.ui.theme.AppDimens
import com.huawenda.shift.ui.theme.AppMotion
import com.huawenda.shift.ui.theme.AppTheme
import com.huawenda.shift.ui.theme.ThemeMode
import com.huawenda.shift.ui.wizard.WizardScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // 系统开屏（深青底 + 昼夜图形）退出后，由 Compose 品牌开屏无缝接上，读完数据淡入应用
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val vm = ViewModelProvider(this, AppViewModel.factory(application as ShiftApplication))[AppViewModel::class.java]
        // 只有进程冷启动（数据尚未读完）才展示品牌开屏；旋转/重建直接进页面
        val isColdStart = !vm.loaded.value
        setContent {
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
                    // 品牌开屏至少展示 450ms，避免数据加载过快时只闪一帧
                    val splashStart = remember { SystemClock.elapsedRealtime() }
                    var splashVisible by remember { mutableStateOf(isColdStart) }
                    LaunchedEffect(loaded) {
                        if (splashVisible && loaded) {
                            val elapsed = SystemClock.elapsedRealtime() - splashStart
                            if (elapsed < AppMotion.splashHoldMs) delay(AppMotion.splashHoldMs - elapsed)
                            splashVisible = false
                        }
                    }
                    Crossfade(targetState = splashVisible, animationSpec = AppMotion.splashCrossfade, label = "splashToApp") { showSplash ->
                        if (showSplash) {
                            SplashBrand()
                        } else if (roster.members.isEmpty()) {
                            WizardScreen(vm)
                        } else {
                            AppRoot(
                                vm = vm,
                                darkTheme = darkTheme,
                                onToggleTheme = { vm.setThemeMode(if (darkTheme) ThemeMode.LIGHT else ThemeMode.DARK) },
                            )
                        }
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

/**
 * 品牌开屏：深青底（与系统 Splash 同色）+ 昼夜图形 + 应用名，图形轻微放大淡入；
 * 数据加载完成后由 Crossfade 淡入应用主体。
 */
@Composable
private fun SplashBrand() {
    val bg = colorResource(R.color.ic_launcher_background)
    val c = AppTheme.colors
    val scale = remember { Animatable(0.86f) }
    LaunchedEffect(Unit) {
        scale.animateTo(1f, AppMotion.springBouncy)
    }
    val progress = ((scale.value - 0.86f) / 0.14f).coerceIn(0f, 1f)
    Box(
        modifier = Modifier.fillMaxSize().background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                alpha = progress
            },
        ) {
            Image(
                painter = painterResource(R.drawable.splash_mark),
                contentDescription = null,
                modifier = Modifier.size(116.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "昼夜",
                style = MaterialTheme.typography.headlineMedium,
                color = c.plaqueText,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "个人倒班记录本",
                style = MaterialTheme.typography.labelMedium,
                color = c.plaqueMuted,
            )
        }
    }
}

/** 底部胶囊顺序与 Web 移动端一致：矩阵 / 概览 / 设置；默认落在概览。 */
private enum class MainTab(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    Matrix("矩阵", Icons.AutoMirrored.Outlined.List, Icons.AutoMirrored.Filled.List),
    Overview("概览", Icons.Outlined.DateRange, Icons.Filled.DateRange),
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
        // 三个一级页各自保存 rememberSaveable 状态（滚动位置、筛选、视图模式等），
        // 切到别的页再切回来时恢复到离开前，不重新初始化
        val tabStates = rememberSaveableStateHolder()
        val onMonthChange: (MonthKey) -> Unit = { monthText = Periods.monthKeyToString(it) }
        // 切页位移与底栏指示块共用同一弹簧规格：向右切换时新页自右侧轻移进入、旧页向左让出，
        // 反向对称；淡入用 fadeMedium、淡出用 fadeFast，与指示块同步起止
        val shiftPx = with(LocalDensity.current) { AppDimens.tabSwitchShift.roundToPx() }
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                val direction = if (forward) 1 else -1
                (
                    slideInHorizontally(animationSpec = AppMotion.springOffset) { shiftPx * direction } +
                        fadeIn(animationSpec = AppMotion.fadeMedium)
                    ) togetherWith (
                    slideOutHorizontally(animationSpec = AppMotion.springOffset) { -shiftPx * direction } +
                        fadeOut(animationSpec = AppMotion.fadeFast)
                    )
            },
            label = "tabSwitch",
        ) { current ->
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(bottom = if (current == MainTab.Matrix) inner.calculateBottomPadding() else 0.dp),
            ) {
                tabStates.SaveableStateProvider(current.name) {
                    when (current) {
                        MainTab.Matrix -> MatrixScreen(vm, monthKey, onMonthChange, darkTheme, onToggleTheme)
                        MainTab.Overview -> OverviewScreen(vm, monthKey, onMonthChange, darkTheme, onToggleTheme)
                        MainTab.Settings -> SettingsScreen(vm, monthKey, onMonthChange, darkTheme, onToggleTheme)
                    }
                }
            }
        }
    }
}
