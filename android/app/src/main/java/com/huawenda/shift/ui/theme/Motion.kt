package com.huawenda.shift.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * 全局动效 token（规范见 docs/motion-guide.md）：
 * - 位置 / 宽度 / 缩放：弹簧（spring*）
 * - 透明度 / 颜色 / 内容切换：缓动（fade*）
 * 页面与组件不得再直接写 tween / spring 数字。
 */
object AppMotion {
    val springFast = spring<Float>(dampingRatio = 0.82f, stiffness = 900f)
    val springDefault = spring<Float>(dampingRatio = 0.80f, stiffness = 420f)
    val springSlow = spring<Float>(dampingRatio = 0.85f, stiffness = 220f)
    val springDefaultDp: SpringSpec<Dp> = spring(dampingRatio = 0.80f, stiffness = 420f)
    val springSize: SpringSpec<IntSize> = spring(dampingRatio = 0.80f, stiffness = 420f)
    /** 与 `springDefault` / `springDefaultDp` 同参数，用于一级页切换的横向位移，保证与底栏指示块同帧起止。 */
    val springOffset: SpringSpec<IntOffset> = spring(dampingRatio = 0.80f, stiffness = 420f)

    /** 仅开屏图形入场使用，允许轻微回弹。 */
    val springBouncy: SpringSpec<Float> = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)

    val fadeFast = tween<Float>(160, easing = FastOutSlowInEasing)
    val fadeMedium = tween<Float>(240, easing = FastOutSlowInEasing)
    val fadeSlow = tween<Float>(320, easing = FastOutSlowInEasing)
    val fadeColorFast = tween<Color>(160, easing = FastOutSlowInEasing)

    /** 品牌开屏最短展示时间（ms）。 */
    const val splashHoldMs = 450L

    /** 开屏 → 应用主体的淡入。 */
    val splashCrossfade = tween<Float>(260, easing = FastOutSlowInEasing)
}
