package com.huawenda.shift.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.huawenda.shift.domain.period.MonthKey
import com.huawenda.shift.domain.period.Periods
import com.huawenda.shift.ui.theme.AppDimens
import com.huawenda.shift.ui.theme.AppMotion
import com.huawenda.shift.ui.theme.AppTheme

/** 顶栏（Web TopBar）：月份胶囊（‹ 月份 › 回到本月）+ 右侧主题切换。 */
@Composable
fun AppTopBar(
    monthKey: MonthKey,
    atCurrentMonth: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AppTheme.colors
    // 顶栏白色背景向上延伸到状态栏区域，状态栏与应用顶栏同色
    Column(modifier.fillMaxWidth().background(c.surface).statusBarsPadding()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(AppDimens.topBarHeight)
                .padding(horizontal = AppDimens.topBarPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .height(AppDimens.monthPillHeight)
                    .clip(RoundedCornerShape(10.dp))
                    .border(0.5.dp, c.divider, RoundedCornerShape(10.dp))
                    .background(c.surface)
                    .padding(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TopBarArrow(Icons.Filled.KeyboardArrowLeft, "上一期", onPrev)
                // 切月时月份文字短淡入淡出，不做横向滑动
                Crossfade(
                    targetState = Periods.formatMonthTitle(monthKey),
                    animationSpec = AppMotion.fadeFast,
                    label = "monthTitle",
                ) { title ->
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        color = c.textPrimary,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(min = 104.dp).padding(horizontal = 4.dp),
                    )
                }
                TopBarArrow(Icons.Filled.KeyboardArrowRight, "下一期", onNext)
                Spacer(Modifier.width(2.dp))
                Surface(
                    onClick = onToday,
                    enabled = !atCurrentMonth,
                    shape = RoundedCornerShape(6.dp),
                    color = c.surfaceVariant,
                    contentColor = if (atCurrentMonth) c.textDisabled else c.textPrimary,
                ) {
                    Text(
                        "回到本月",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (atCurrentMonth) c.textDisabled else c.textPrimary,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
                Spacer(Modifier.width(2.dp))
            }
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(AppDimens.topIconButton)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onToggleTheme),
                contentAlignment = Alignment.Center,
            ) {
                ThemeGlyph(dark = darkTheme)
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = c.divider)
    }
}

@Composable
internal fun TopBarArrow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(AppDimens.monthPillArrow)
            .clip(RoundedCornerShape(7.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = AppTheme.colors.textPrimary,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** 主题切换图形：深色显示太阳，浅色显示月牙。 */
@Composable
internal fun ThemeGlyph(dark: Boolean) {
    val fg = AppTheme.colors.textPrimary
    val bg = AppTheme.colors.surface
    Canvas(modifier = Modifier.size(18.dp)) {
        val r = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        if (dark) {
            drawCircle(color = fg, radius = r * 0.42f, center = center)
            for (i in 0 until 8) {
                val angle = Math.toRadians(i * 45.0)
                val from = Offset(
                    center.x + Math.cos(angle).toFloat() * r * 0.68f,
                    center.y + Math.sin(angle).toFloat() * r * 0.68f,
                )
                val to = Offset(
                    center.x + Math.cos(angle).toFloat() * r * 0.92f,
                    center.y + Math.sin(angle).toFloat() * r * 0.92f,
                )
                drawLine(color = fg, start = from, end = to, strokeWidth = 1.6.dp.toPx())
            }
        } else {
            drawCircle(color = fg, radius = r * 0.85f, center = center)
            drawCircle(
                color = bg,
                radius = r * 0.72f,
                center = Offset(center.x + r * 0.42f, center.y - r * 0.38f),
            )
        }
    }
}

/** 页面标题块（Web .canvas-head + .canvas-sub）：大标题 + 右侧工具 + 胶囊铭牌 + 分隔线。 */
@Composable
fun AppPageHead(
    title: String,
    meta: String,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val c = AppTheme.colors
    Column(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = AppDimens.pageMargin, vertical = 8.dp)) {
            // 标题行固定最小高度 = 分段控件高度，避免带/不带右侧控件时页头高度不一致
            Row(Modifier.fillMaxWidth().heightIn(min = AppDimens.segmentHeight), verticalAlignment = Alignment.CenterVertically) {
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
                    content = trailing,
                )
            }
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(AppDimens.controlRadius))
                    .border(0.5.dp, c.divider, RoundedCornerShape(AppDimens.controlRadius))
                    .background(c.surfaceVariant)
                    .padding(horizontal = 10.dp, vertical = 2.dp),
            ) {
                Text(
                    meta,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = c.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = AppDimens.pageMargin),
            thickness = 0.5.dp,
            color = c.divider,
        )
    }
}

/** 分区标题（Web settings-section 左侧强调竖条 + 17sp 标题 + 可选副标题 / 右操作）。 */
@Composable
fun AppSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val c = AppTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = AppDimens.pageMargin,
                end = AppDimens.pageMargin,
                top = 16.dp,
                bottom = 8.dp,
            ),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            }
        }
        if (trailing != null) {
            Row(verticalAlignment = Alignment.CenterVertically, content = trailing)
        }
    }
}
