package com.huawenda.shift.ui.overview

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.huawenda.shift.ui.AppViewModel
import com.huawenda.shift.ui.theme.OriginTheme

@Composable
fun OverviewScreen(vm: AppViewModel) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text("月度概览 · 施工中", color = OriginTheme.colors.textSecondary)
    }
}
