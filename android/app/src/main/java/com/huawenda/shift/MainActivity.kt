package com.huawenda.shift

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import com.huawenda.shift.ui.AppViewModel
import com.huawenda.shift.ui.matrix.MatrixScreen
import com.huawenda.shift.ui.overview.OverviewScreen
import com.huawenda.shift.ui.settings.SettingsScreen
import com.huawenda.shift.ui.theme.OriginTheme
import com.huawenda.shift.ui.wizard.WizardScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OriginTheme {
                val vm: AppViewModel = viewModel()
                val loaded by vm.loaded.collectAsState()
                val roster by vm.roster.collectAsState()
                when {
                    !loaded -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    roster.members.isEmpty() -> WizardScreen(vm)
                    else -> AppRoot(vm)
                }
            }
        }
    }
}

private enum class MainTab(val label: String, val icon: ImageVector) {
    Overview("月度概览", Icons.Filled.DateRange),
    Matrix("全员矩阵", Icons.AutoMirrored.Filled.List),
    Settings("设置", Icons.Filled.Settings),
}

@Composable
private fun AppRoot(vm: AppViewModel) {
    var tab by rememberSaveable { mutableStateOf(MainTab.Overview) }
    Scaffold(
        containerColor = OriginTheme.colors.canvas,
        bottomBar = {
            NavigationBar(containerColor = OriginTheme.colors.surface) {
                MainTab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) },
                    )
                }
            }
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            when (tab) {
                MainTab.Overview -> OverviewScreen(vm)
                MainTab.Matrix -> MatrixScreen(vm)
                MainTab.Settings -> SettingsScreen(vm)
            }
        }
    }
}
