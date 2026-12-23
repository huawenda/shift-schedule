package com.huawenda.shift.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.huawenda.shift.ui.theme.AppMotion
import kotlinx.coroutines.launch

/**
 * 弹窗内容统一入场：透明度 fadeFast + 缩放 0.96→1 springFast（中心缩放）。
 * 用法：把返回值 then 到弹窗卡片 Surface 的 modifier 上。
 */
@Composable
fun rememberDialogEnterModifier(): Modifier {
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(0.96f) }
    LaunchedEffect(Unit) {
        launch { alpha.animateTo(1f, AppMotion.fadeFast) }
        scale.animateTo(1f, AppMotion.springFast)
    }
    return Modifier.graphicsLayer {
        this.alpha = alpha.value
        scaleX = scale.value
        scaleY = scale.value
    }
}

/**
 * 底部弹层统一入场：透明度 fadeFast + 自底部滑入（springSlow，位移 = 自身高度）。
 * 用法：把返回值 then 到底部弹层卡片 Surface 的 modifier 上。
 */
@Composable
fun rememberSheetEnterModifier(): Modifier {
    val alpha = remember { Animatable(0f) }
    val slide = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        launch { alpha.animateTo(1f, AppMotion.fadeFast) }
        slide.animateTo(0f, AppMotion.springSlow)
    }
    return Modifier.graphicsLayer {
        this.alpha = alpha.value
        translationY = slide.value * size.height
    }
}
