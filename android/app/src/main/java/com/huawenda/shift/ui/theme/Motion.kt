package com.huawenda.shift.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.Dp

object OriginMotion {
    val springFast = spring<Float>(dampingRatio = 0.82f, stiffness = 900f)
    val springDefault = spring<Float>(dampingRatio = 0.80f, stiffness = 420f)
    val springSlow = spring<Float>(dampingRatio = 0.85f, stiffness = 220f)
    val springDefaultDp: SpringSpec<Dp> = spring(dampingRatio = 0.80f, stiffness = 420f)
    val fadeFast = tween<Float>(160, easing = FastOutSlowInEasing)
    val fadeMedium = tween<Float>(240, easing = FastOutSlowInEasing)
    const val SPRING_STIFFNESS_DEFAULT = Spring.StiffnessMediumLow
}
