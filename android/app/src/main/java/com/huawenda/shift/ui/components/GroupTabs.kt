package com.huawenda.shift.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huawenda.shift.ui.theme.AppMotion
import com.huawenda.shift.ui.theme.AppTheme

/** 分组页签项：id 用于选中判断，label 显示名，count 可选（人数）。 */
data class GroupTab(val id: String, val label: String, val count: Int? = null)

/**
 * 分组页签（成员区与矩阵页共用）：瓦片灰轨道 + 选中胶囊，横向可滚动；
 * 槽背景宽度随页签数量收缩，不撑满整行。
 * 选中胶囊在轨道内按各项实际宽度滑动（与底部导航同一套弹簧动效），不再瞬时切换。
 */
@Composable
fun GroupTabs(
    tabs: List<GroupTab>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AppTheme.colors
    val density = LocalDensity.current
    val gapPx = with(density) { 2.dp.roundToPx() }
    val selectedIndex = tabs.indexOfFirst { it.id == selectedId }
    var itemWidths by remember(tabs.size) { mutableStateOf(IntArray(tabs.size)) }
    val startPx = if (selectedIndex >= 0) {
        itemWidths.take(selectedIndex).sum() + selectedIndex * gapPx
    } else {
        0
    }
    val selectedWidthPx = if (selectedIndex >= 0) itemWidths.getOrElse(selectedIndex) { 0 } else 0
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(c.surfaceSelected)
            .horizontalScroll(rememberScrollState())
            .padding(2.dp),
    ) {
        Box {
            // 选中胶囊在底层，按选中项的实际位置与宽度滑动；
            // 宽度量出来之后才挂载指示块，首次进入页面直接落在目标位置、不会触发一次入场滑动
            Box(Modifier.matchParentSize()) {
                if (selectedWidthPx > 0) {
                    TabIndicator(startPx = startPx, widthPx = selectedWidthPx, color = c.tabSelected)
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { index, tab ->
                    val selected = index == selectedIndex
                    val interactionSource = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .onSizeChanged { size ->
                                if (itemWidths.getOrNull(index) != size.width) {
                                    itemWidths = itemWidths.copyOf().also { it[index] = size.width }
                                }
                            }
                            .clip(RoundedCornerShape(6.dp))
                            // 只保留白色选中胶囊的滑动，不要点击时的灰色水波纹
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab,
                            ) { onSelect(tab.id) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            tab.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (selected) c.textPrimary else c.textSecondary,
                            maxLines = 1,
                        )
                        if (tab.count != null) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                "${tab.count}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = c.textTertiary,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 选中胶囊：只在已量出宽度后进入组合，首次出现即直接位于目标位置，后续切换页签才做弹簧滑动。 */
@Composable
private fun TabIndicator(startPx: Int, widthPx: Int, color: Color) {
    val density = LocalDensity.current
    val indicatorStart by animateDpAsState(
        targetValue = with(density) { startPx.toDp() },
        animationSpec = AppMotion.springDefaultDp,
        label = "groupTabIndicatorStart",
    )
    val indicatorWidth by animateDpAsState(
        targetValue = with(density) { widthPx.toDp() },
        animationSpec = AppMotion.springDefaultDp,
        label = "groupTabIndicatorWidth",
    )
    Box(
        modifier = Modifier
            .offset { IntOffset(indicatorStart.roundToPx(), 0) }
            .width(indicatorWidth)
            .fillMaxHeight()
            .clip(RoundedCornerShape(6.dp))
            .background(color),
    )
}
