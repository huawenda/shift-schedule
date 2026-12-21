package com.huawenda.shift.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.huawenda.shift.ui.theme.AppDimens
import com.huawenda.shift.ui.theme.AppMotion
import com.huawenda.shift.ui.theme.AppTheme

/** 底部导航项：未选中用轮廓图标，选中用填充图标。 */
data class AppNavItem(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

/**
 * 悬浮胶囊底部导航：54dp 高、`surfaceVariant` 底 + 轻柔投影，整体水平居中；
 * 胶囊宽度与选中指示块宽度都按各项「图标 + 文本 + 内边距」的实际宽度自适应，不再等分定宽。
 * 选中项内嵌 `surfaceSelected` 小胶囊并随切换滑动，图标切填充、图标与文字用 `brand`。
 */
@Composable
fun AppBottomBar(
    items: List<AppNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val c = AppTheme.colors
    val density = LocalDensity.current
    val selected = selectedIndex.coerceIn(0, items.lastIndex)
    var itemWidths by remember(items.size) { mutableStateOf(IntArray(items.size)) }
    val startPx = itemWidths.take(selected).sum()
    val selectedWidthPx = itemWidths.getOrElse(selected) { 0 }
    val indicatorStart by animateDpAsState(
        targetValue = with(density) { startPx.toDp() },
        animationSpec = AppMotion.springDefaultDp,
        label = "bottomNavIndicatorStart",
    )
    val indicatorWidth by animateDpAsState(
        targetValue = with(density) { selectedWidthPx.toDp() },
        animationSpec = AppMotion.springDefaultDp,
        label = "bottomNavIndicatorWidth",
    )
    val inset = AppDimens.floatingBarIndicatorInset
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                top = AppDimens.floatingBarTop,
                bottom = AppDimens.floatingBarBottom,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.height(AppDimens.floatingBarHeight),
            shape = CircleShape,
            color = c.surfaceVariant,
            tonalElevation = 0.dp,
            shadowElevation = 8.dp,
        ) {
            Box(Modifier.fillMaxHeight()) {
                if (selectedWidthPx > 0) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset((indicatorStart + inset).roundToPx(), 0) }
                            .width((indicatorWidth - inset * 2).coerceAtLeast(0.dp))
                            .fillMaxHeight()
                            .padding(vertical = inset)
                            .clip(CircleShape)
                            .background(c.surfaceSelected),
                    )
                }
                Row(Modifier.fillMaxHeight()) {
                    items.forEachIndexed { index, item ->
                        val isSelected = index == selected
                        val interactionSource = remember { MutableInteractionSource() }
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .onSizeChanged { size ->
                                    if (itemWidths.getOrNull(index) != size.width) {
                                        itemWidths = itemWidths.copyOf().also { it[index] = size.width }
                                    }
                                }
                                .clip(CircleShape)
                                // 只保留选中指示块的滑动动效，不要点击时的水波纹 / 光晕
                                .selectable(
                                    selected = isSelected,
                                    interactionSource = interactionSource,
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = { onSelect(index) },
                                )
                                .padding(
                                    horizontal = AppDimens.floatingBarItemPadding,
                                    vertical = 4.dp,
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = if (isSelected) item.selectedIcon else item.icon,
                                contentDescription = item.label,
                                tint = if (isSelected) c.brand else c.textSecondary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                item.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) c.brand else c.textSecondary,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
