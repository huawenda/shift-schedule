package com.huawenda.shift.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huawenda.shift.domain.model.ShiftType
import com.huawenda.shift.ui.theme.DarkColors
import com.huawenda.shift.ui.theme.OriginDimens
import com.huawenda.shift.ui.theme.OriginTheme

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
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(OriginDimens.iconButtonSize),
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

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null) {
    val c = OriginTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = OriginDimens.sectionTitleIndent, end = OriginDimens.pageMargin, top = 20.dp, bottom = 10.dp),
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
) {
    val c = OriginTheme.colors
    val textColor = if (enabled) c.textPrimary else c.textDisabled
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
            Text("›", style = MaterialTheme.typography.titleLarge, color = c.textTertiary, modifier = Modifier.padding(start = 6.dp))
        }
    }
}

@Composable
fun RowDivider(indent: androidx.compose.ui.unit.Dp = OriginDimens.rowHorizontalPadding) {
    HorizontalDivider(
        modifier = Modifier.padding(start = indent),
        thickness = 1.dp,
        color = OriginTheme.colors.divider,
    )
}

/** 分段页签：灰槽 + 白色选中胶囊（实测 66×30dp 每段，这里建议高度 34dp 兼顾热区） */
@Composable
fun SegmentedTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OriginTheme.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(c.surfaceContainer)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 32.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) c.surface else Color.Transparent)
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) c.textPrimary else c.textSecondary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

data class ShiftTone(val bg: Color, val ink: Color)

/** 班次六色（浅 / 深两套，与设计系统文档 §2 一致） */
@Composable
fun shiftTone(shift: ShiftType): ShiftTone {
    val dark = OriginTheme.colors == DarkColors
    return when (shift) {
        ShiftType.DAY -> if (dark) ShiftTone(Color(0xFF10344A), Color(0xFF8FD8F5)) else ShiftTone(Color(0xFFDFF3FF), Color(0xFF02689F))
        ShiftType.NIGHT -> if (dark) ShiftTone(Color(0xFF1B3358), Color(0xFFA9C8F2)) else ShiftTone(Color(0xFF1E3A5F), Color(0xFFEEF4FB))
        ShiftType.REST -> if (dark) ShiftTone(Color(0xFF10382A), Color(0xFF7FD9A8)) else ShiftTone(Color(0xFFDCFCE7), Color(0xFF047857))
        ShiftType.DAY_SPECIAL -> if (dark) ShiftTone(Color(0xFF3D3110), Color(0xFFF0C66E)) else ShiftTone(Color(0xFFFFF0C2), Color(0xFFB45309))
        ShiftType.NIGHT_SPECIAL -> if (dark) ShiftTone(Color(0xFF3D2113), Color(0xFFF0A172)) else ShiftTone(Color(0xFFFDE7C7), Color(0xFF9A3412))
        ShiftType.LEAVE -> if (dark) ShiftTone(Color(0xFF262B31), Color(0xFFB6BFC9)) else ShiftTone(Color(0xFFE5E7EB), Color(0xFF475467))
    }
}

/** 班次色块：圆角 12dp，单字显示（矩阵 / 图例 / 选项共用） */
@Composable
fun ShiftChip(
    shift: ShiftType,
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

/** 月份导航行：‹ 2026 年 12 月 › + 非本期时显示「回到本期」 */
@Composable
fun MonthNavRow(monthKey: com.huawenda.shift.domain.period.MonthKey, isCurrent: Boolean, onPrev: () -> Unit, onNext: () -> Unit, onToday: () -> Unit) {
    val c = OriginTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrev) {
            Icon(androidx.compose.material.icons.Icons.Filled.KeyboardArrowLeft, contentDescription = "上一月", tint = c.textPrimary)
        }
        Text(
            com.huawenda.shift.domain.period.Periods.formatMonthTitle(monthKey),
            style = MaterialTheme.typography.titleMedium,
            color = c.textPrimary,
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        IconButton(onClick = onNext) {
            Icon(androidx.compose.material.icons.Icons.Filled.KeyboardArrowRight, contentDescription = "下一月", tint = c.textPrimary)
        }
        if (!isCurrent) {
            Text(
                "回到本期",
                style = MaterialTheme.typography.labelLarge,
                color = c.brand,
                modifier = Modifier.padding(horizontal = 8.dp).clickable(onClick = onToday),
            )
        }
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
    Surface(modifier = modifier, shape = RoundedCornerShape(18.dp), color = OriginTheme.colors.surface, border = BorderStroke(1.dp, OriginTheme.colors.divider)) {
        content()
    }
}
