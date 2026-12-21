package com.huawenda.shift.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huawenda.shift.ui.theme.OriginDimens
import com.huawenda.shift.ui.theme.OriginMotion
import com.huawenda.shift.ui.theme.OriginTheme
import com.huawenda.shift.ui.theme.shiftTone

/** 顶栏：64dp 高，可选返回圆钮与尾部操作 */
@Composable
fun OriginTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val c = OriginTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(OriginDimens.topBarHeight)
            .padding(horizontal = OriginDimens.pageMargin),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            CircleIconButton(icon = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", onClick = onBack)
            Spacer(Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                color = c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = c.textSecondary, maxLines = 1)
            }
        }
        actions()
    }
}

/** 40dp 圆形图标按钮（底色 surfaceVariant） */
@Composable
fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    filled: Boolean = false,
) {
    val c = OriginTheme.colors
    Box(modifier = modifier.size(OriginDimens.iconButtonTouch).clip(CircleShape).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier.size(OriginDimens.iconButtonSize),
            shape = CircleShape,
            color = if (filled) (if (enabled) c.brand else c.brandDisabled) else c.surfaceVariant,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    icon,
                    contentDescription = contentDescription,
                    tint = if (filled) Color.White else if (enabled) c.textPrimary else c.textDisabled,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null) {
    val c = OriginTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = OriginDimens.sectionTitleIndent, end = OriginDimens.pageMargin, top = OriginDimens.sectionTitleTop, bottom = OriginDimens.sectionTitleBottom),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
        trailing?.invoke(this)
    }
}

/** 18dp 圆角白卡片，无投影；宽度填满内容区（左右 20dp 边距由外层或自身处理） */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(0.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = OriginTheme.colors
    val shape = RoundedCornerShape(OriginDimens.cardRadius)
    val base = modifier
        .fillMaxWidth()
        .padding(horizontal = OriginDimens.pageMargin)
        .clip(shape)
        .background(c.surface)
    Column(
        modifier = if (onClick != null) base.clickable(onClick = onClick) else base,
    ) {
        Column(modifier = Modifier.padding(padding), content = content)
    }
}

/** 设置风格列表行：最小高 54dp，整行可点，可选尾箭头 / 尾部内容 */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailingText: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    showChevron: Boolean = false,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    titleColor: Color = OriginTheme.colors.textPrimary,
    chevronColor: Color = OriginTheme.colors.textTertiary,
) {
    val c = OriginTheme.colors
    val textColor = if (enabled) titleColor else c.textDisabled
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = OriginDimens.rowHeight)
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier)
            .padding(horizontal = OriginDimens.rowHorizontalPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = textColor)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            }
        }
        if (trailingText != null) {
            Text(trailingText, style = MaterialTheme.typography.labelMedium, color = c.textTertiary)
            Spacer(Modifier.width(6.dp))
        }
        if (trailing != null) trailing()
        if (showChevron) {
            Icon(
                Icons.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = chevronColor,
                modifier = Modifier.padding(start = 2.dp).size(20.dp),
            )
        }
    }
}

/** 添加行（布局规范 §5.4）：54dp 高，brand 色「＋ 文案」，整行可点。 */
@Composable
fun OriginAddRow(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OriginTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = OriginDimens.rowHeight)
            .clickable(onClick = onClick)
            .padding(horizontal = OriginDimens.rowHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.Add,
            contentDescription = null,
            tint = c.brand,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = c.brand,
        )
    }
}

@Composable
fun RowDivider(indent: androidx.compose.ui.unit.Dp = OriginDimens.rowHorizontalPadding) {
    HorizontalDivider(
        modifier = Modifier.padding(start = indent),
        thickness = 0.5.dp,
        color = OriginTheme.colors.divider,
    )
}

/** 分段页签：灰槽 + 滑动的白色选中胶囊（OriginOS §9.3），热区高度 40dp */
@Composable
fun SegmentedTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OriginTheme.colors
    val thumbColor = if (c == com.huawenda.shift.ui.theme.DarkColors) c.surfaceSelected else c.surface
    Surface(
        modifier = modifier
            .height(OriginDimens.segmentHeight),
        shape = RoundedCornerShape(50),
        color = c.surfaceContainer,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val segmentWidth = maxWidth / options.size
            val offset by animateDpAsState(
                targetValue = segmentWidth * selectedIndex.coerceIn(0, options.lastIndex),
                animationSpec = OriginMotion.springDefaultDp,
                label = "segmentThumb",
            )
            Box(
                modifier = Modifier
                    .offset(x = offset)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .padding(OriginDimens.segmentInset)
                    .clip(RoundedCornerShape(50))
                    .background(thumbColor),
            )
            Row(Modifier.fillMaxSize()) {
                options.forEachIndexed { index, label ->
                    val selected = index == selectedIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .clickable { if (!selected) onSelect(index) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) c.textPrimary else c.textSecondary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

/** 班次色块：圆角 12dp，单字显示（矩阵 / 图例 / 选项共用） */
@Composable
fun ShiftChip(
    shift: com.huawenda.shift.domain.model.ShiftType,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    showLabel: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val tone = shiftTone(shift)
    val shape = RoundedCornerShape(12.dp)
    val base = modifier
        .clip(shape)
        .background(tone.bg)
        .then(
            if (selected) Modifier.then(Modifier.background(Color.Transparent)).clip(shape) else Modifier
        )
    Box(
        modifier = if (onClick != null) base.clickable(onClick = onClick) else base,
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (showLabel) shift.label else shift.short,
            color = tone.ink,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (showLabel) 14.sp else 12.sp,
            maxLines = 1,
        )
    }
}

@Composable
fun EmptyState(title: String, description: String, modifier: Modifier = Modifier) {
    val c = OriginTheme.colors
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
        Spacer(Modifier.height(6.dp))
        Text(description, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
    }
}

/** 主按钮（品牌蓝胶囊）；enabled=false 用 brandDisabled */
@Composable
fun OriginPrimaryButton(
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
        color = if (enabled) c.brand else c.brandDisabled,
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 24.dp)) {
            Text(text, style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun OriginSecondaryButton(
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
        color = c.brandContainer,
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 24.dp)) {
            Text(text, style = MaterialTheme.typography.labelLarge, color = if (enabled) c.brand else c.textDisabled)
        }
    }
}

@Composable
fun OutlineCardBorder(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(modifier = modifier, shape = RoundedCornerShape(18.dp), color = OriginTheme.colors.surface, border = BorderStroke(0.5.dp, OriginTheme.colors.divider)) {
        content()
    }
}
