package com.huawenda.shift.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.huawenda.shift.ui.theme.OriginDimens
import com.huawenda.shift.ui.theme.OriginMotion
import com.huawenda.shift.ui.theme.OriginTheme

/** OriginOS 大标题页头：左大标题 + 副标题，右侧圆形操作按钮 */
@Composable
fun OriginLargeHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val c = OriginTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = OriginDimens.pageMargin,
                end = OriginDimens.pageMargin,
                top = OriginDimens.largeHeaderPaddingTop,
                bottom = OriginDimens.largeHeaderPaddingBottom,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

/**
 * 带月份翻页的一级页页头（布局规范 §4.1）：
 * 第一行 = 大标题 + 右侧操作；第二行 = 本期信息 +（非本期时）回到本月 + 月份翻页胶囊。
 */
@Composable
fun OriginPeriodHeader(
    title: String,
    subtitle: String,
    monthKey: com.huawenda.shift.domain.period.MonthKey,
    isCurrent: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val c = OriginTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = OriginDimens.pageMargin,
                end = OriginDimens.pageMargin,
                top = OriginDimens.largeHeaderPaddingTop,
                bottom = OriginDimens.largeHeaderPaddingBottom,
            ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                color = c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = c.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (!isCurrent) {
                Spacer(Modifier.width(6.dp))
                Surface(
                    onClick = onToday,
                    shape = CircleShape,
                    color = c.brandContainer,
                ) {
                    Text(
                        "回到本月",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = c.brand,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            MonthPager(monthKey = monthKey, onPrev = onPrev, onNext = onNext)
        }
    }
}

/** 月份翻页胶囊：高 40，左右箭头各 40 热区，中间月份 titleSmall。 */
@Composable
fun MonthPager(
    monthKey: com.huawenda.shift.domain.period.MonthKey,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OriginTheme.colors
    Surface(
        modifier = modifier.height(40.dp),
        shape = CircleShape,
        color = c.surface,
        contentColor = c.textPrimary,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PagerArrow(
                icon = Icons.Filled.KeyboardArrowLeft,
                contentDescription = "上一月",
                onClick = onPrev,
            )
            Text(
                com.huawenda.shift.domain.period.Periods.formatMonthTitle(monthKey),
                style = MaterialTheme.typography.titleSmall,
                color = c.textPrimary,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
            PagerArrow(
                icon = Icons.Filled.KeyboardArrowRight,
                contentDescription = "下一月",
                onClick = onNext,
            )
        }
    }
}

@Composable
private fun PagerArrow(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = OriginTheme.colors.textPrimary,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** OriginOS 填充式输入框：圆角 12dp 浅底、无重描边，聚焦时品牌色内描边 */
@Composable
fun OriginTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val c = OriginTheme.colors
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Column(modifier) {
        if (label != null) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = c.textSecondary,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
            )
        }
        TextFieldCore(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(if (enabled) c.surfaceContainer else c.surfaceContainer.copy(alpha = 0.5f))
                .then(if (focused) Modifier.border(1.5.dp, c.brand, shape) else Modifier)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = if (enabled) c.textPrimary else c.textDisabled),
            cursorColor = c.brand,
            placeholder = placeholder,
            placeholderStyle = MaterialTheme.typography.bodyLarge,
            placeholderColor = c.textTertiary,
            enabled = enabled,
            singleLine = singleLine,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            onFocusChange = { focused = it },
        )
    }
}

/** 小号胶囊内联输入（待办添加行） */
@Composable
fun OriginInlineField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val c = OriginTheme.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(c.surfaceContainer)
            .padding(horizontal = 16.dp, vertical = 11.dp),
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.textPrimary),
            cursorBrush = SolidColor(c.brand),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = c.textTertiary)
                    inner()
                }
            },
        )
    }
}

/** OriginOS 风格对话框：大圆角 28dp、白底、右对齐文字按钮 */
@Composable
fun OriginDialog(
    onDismiss: () -> Unit,
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    dismissText: String? = "取消",
    confirmEnabled: Boolean = true,
    danger: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = OriginTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = c.surface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 10.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
                Spacer(Modifier.height(12.dp))
                Column(content = content)
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    if (dismissText != null) {
                        TextButton(onClick = onDismiss) {
                            Text(dismissText, style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    TextButton(onClick = onConfirm, enabled = confirmEnabled) {
                        Text(
                            confirmText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = when {
                                !confirmEnabled -> c.textDisabled
                                danger -> c.danger
                                else -> c.brand
                            },
                        )
                    }
                }
            }
        }
    }
}

/** 底部导航项：未选中用轮廓图标，选中用填充图标。 */
data class OriginNavItem(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

/**
 * OriginOS 悬浮胶囊底部导航（§9.2）：54dp 高整条胶囊、`surfaceVariant` 底 + 轻柔投影；
 * 选中项内嵌 `surfaceSelected` 小胶囊并随切换滑动，图标切填充、图标与文字用 `brand`。
 */
@Composable
fun OriginBottomBar(
    items: List<OriginNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val c = OriginTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = OriginDimens.pageMargin,
                end = OriginDimens.pageMargin,
                top = OriginDimens.floatingBarTop,
                bottom = OriginDimens.floatingBarBottom,
            ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(OriginDimens.floatingBarHeight),
            shape = CircleShape,
            color = c.surfaceVariant,
            tonalElevation = 0.dp,
            shadowElevation = 8.dp,
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val itemWidth = maxWidth / items.size
                val indicatorOffset by animateDpAsState(
                    targetValue = itemWidth * selectedIndex.coerceIn(0, items.lastIndex),
                    animationSpec = OriginMotion.springDefaultDp,
                    label = "bottomNavIndicator",
                )
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(itemWidth)
                        .fillMaxHeight()
                        .padding(
                            horizontal = OriginDimens.floatingBarIndicatorInset,
                            vertical = OriginDimens.floatingBarIndicatorInset,
                        )
                        .clip(CircleShape)
                        .background(c.surfaceSelected),
                )
                Row(Modifier.fillMaxSize()) {
                    items.forEachIndexed { index, item ->
                        val selected = index == selectedIndex
                        val interactionSource = remember { MutableInteractionSource() }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                // 只保留选中指示块的滑动动效，不要点击时的水波纹 / 光晕
                                .selectable(
                                    selected = selected,
                                    interactionSource = interactionSource,
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = { onSelect(index) },
                                )
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.icon,
                                contentDescription = item.label,
                                tint = if (selected) c.brand else c.textSecondary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                item.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) c.brand else c.textSecondary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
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

/** 危险操作按钮：浅红底 + 危险色文字，用于清空 / 删除等需要二次确认的动作。 */
@Composable
fun OriginDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val c = OriginTheme.colors
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(50),
        color = c.dangerContainer,
        contentColor = if (enabled) c.danger else c.textDisabled,
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 24.dp)) {
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
