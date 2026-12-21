package com.huawenda.shift.ui.theme

import androidx.compose.ui.unit.dp

/**
 * 尺寸 Token：手机竖屏单列基准（411dp 宽，布局规范见 `docs/android-layout.md`）。
 * 间距阶梯 4 / 8 / 12 / 16 / 24 / 32；圆角 3 / 4 / 6 / 10 / 12 / 16 / 胶囊。
 */
object OriginDimens {
    // 页面
    val pageMargin = 12.dp
    val blockGap = 12.dp
    val pageBottomPadding = 24.dp

    // 顶栏（Web TopBar：h-14 = 56dp）
    val topBarHeight = 56.dp
    val topBarPadding = 12.dp
    val monthPillHeight = 36.dp
    val monthPillArrow = 32.dp
    val topIconButton = 36.dp

    // 悬浮胶囊底部导航（保留 OriginOS 形态）
    val floatingBarHeight = 54.dp
    val floatingBarTop = 6.dp
    val floatingBarBottom = 12.dp
    val floatingBarIndicatorInset = 4.dp

    // 按钮与控件
    val controlHeight = 36.dp
    val buttonHeight = 34.dp
    val minTouchTarget = 48.dp
    val iconButtonSize = 36.dp
    val iconButtonTouch = 44.dp

    // 卡片 / 列表
    val cardRadius = 10.dp
    val panelRadius = 12.dp
    val dialogRadius = 12.dp
    val controlRadius = 6.dp
    val markRadius = 3.dp
    val subRadius = 4.dp
    val cardPadding = 12.dp
    val cardGap = 12.dp
    val rowHeight = 40.dp
    val rowHorizontalPadding = 10.dp

    // 分段页签（Web segmented：高 34，选中墨底白字）
    val segmentHeight = 34.dp
    val segmentInset = 1.dp

    // 矩阵（Web 移动端：行头 88、日期列 34、行高 36）
    val matrixNameColumn = 88.dp
    val matrixDayColumn = 34.dp
    val matrixHeaderHeight = 44.dp
    val matrixRowHeight = 38.dp
    val matrixPillGap = 4.dp

    // 兼容旧组件（Web 布局重写后不再使用）
    val largeHeaderPaddingTop = 8.dp
    val largeHeaderPaddingBottom = 4.dp
    val sectionTitleIndent = 16.dp
    val sectionTitleTop = 16.dp
    val sectionTitleBottom = 8.dp
}
