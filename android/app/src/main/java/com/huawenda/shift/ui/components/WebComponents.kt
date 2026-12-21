package com.huawenda.shift.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.huawenda.shift.domain.model.ShiftType
import com.huawenda.shift.domain.period.MonthKey
import com.huawenda.shift.domain.period.Periods
import com.huawenda.shift.ui.theme.DarkColors
import com.huawenda.shift.ui.theme.OriginDimens
import com.huawenda.shift.ui.theme.OriginTheme
import com.huawenda.shift.ui.theme.shiftTone

// ─────────────────────────────────────────────────────────────
// 与 Web 移动端（src/styles）对齐的布局组件
// ─────────────────────────────────────────────────────────────

/** 顶栏（Web TopBar）：月份胶囊（‹ 月份 › 回到本月）+ 右侧主题切换。 */
@Composable
fun WebTopBar(
    monthKey: MonthKey,
    atCurrentMonth: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OriginTheme.colors
    Column(modifier.fillMaxWidth().background(c.surface)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(OriginDimens.topBarHeight)
                .padding(horizontal = OriginDimens.topBarPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .height(OriginDimens.monthPillHeight)
                    .clip(RoundedCornerShape(10.dp))
                    .border(0.5.dp, c.divider, RoundedCornerShape(10.dp))
                    .background(c.surface)
                    .padding(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TopBarArrow(Icons.Filled.KeyboardArrowLeft, "上一期", onPrev)
                Text(
                    Periods.formatMonthTitle(monthKey),
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = c.textPrimary,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(min = 104.dp).padding(horizontal = 4.dp),
                )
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
                    .size(OriginDimens.topIconButton)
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
private fun TopBarArrow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(OriginDimens.monthPillArrow)
            .clip(RoundedCornerShape(7.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = OriginTheme.colors.textPrimary,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** 主题切换图形：深色显示太阳，浅色显示月牙。 */
@Composable
private fun ThemeGlyph(dark: Boolean) {
    val fg = OriginTheme.colors.textPrimary
    val bg = OriginTheme.colors.surface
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
fun WebPageHead(
    title: String,
    meta: String,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val c = OriginTheme.colors
    Column(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = OriginDimens.pageMargin, vertical = 8.dp)) {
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
                    content = trailing,
                )
            }
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(OriginDimens.controlRadius))
                    .border(0.5.dp, c.divider, RoundedCornerShape(OriginDimens.controlRadius))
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
            modifier = Modifier.padding(horizontal = OriginDimens.pageMargin),
            thickness = 0.5.dp,
            color = c.divider,
        )
    }
}

/** 分区标题（Web settings-section 左侧强调竖条 + 17sp 标题 + 可选副标题 / 右操作）。 */
@Composable
fun WebSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val c = OriginTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = OriginDimens.pageMargin,
                end = OriginDimens.pageMargin,
                top = 16.dp,
                bottom = 8.dp,
            ),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .padding(top = 4.dp)
                .width(3.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(c.brand),
        )
        Spacer(Modifier.width(8.dp))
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

/** 卡片（Web .card-surface）：白底 + 1px 边 + 10dp 圆角，无投影。 */
@Composable
fun WebCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(OriginDimens.cardPadding),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = OriginTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(OriginDimens.cardRadius),
        color = c.surface,
        border = BorderStroke(0.5.dp, c.divider),
        contentColor = c.textPrimary,
    ) {
        Column(modifier = Modifier.padding(padding), content = content)
    }
}

/** 卡内分隔线（1px，--border）。 */
@Composable
fun WebDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier, thickness = 0.5.dp, color = OriginTheme.colors.divider)
}

/** 分段控件（Web .segmented）：1px 边槽 + 墨底白字选中块。 */
@Composable
fun WebSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false,
) {
    val c = OriginTheme.colors
    val onSelected = if (c == DarkColors) c.canvas else Color.White
    Row(
        modifier = modifier
            .height(OriginDimens.segmentHeight.coerceAtLeast(34.dp))
            .clip(RoundedCornerShape(OriginDimens.controlRadius))
            .border(0.5.dp, c.divider, RoundedCornerShape(OriginDimens.controlRadius))
            .background(c.surface)
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = (if (fillWidth) Modifier.weight(1f) else Modifier)
                    .height(30.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (selected) c.textPrimary else Color.Transparent)
                    .clickable { if (!selected) onSelect(index) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (selected) onSelected else c.textSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

enum class WebButtonKind { Default, Primary, Danger, Quiet }

/** 按钮（Web .btn）：34dp 高、6dp 圆角、1px 描边；墨底主按钮。 */
@Composable
fun WebButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: WebButtonKind = WebButtonKind.Default,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val c = OriginTheme.colors
    val borderColor = when (kind) {
        WebButtonKind.Default -> if (enabled) c.controlOutline else c.divider
        WebButtonKind.Primary -> if (enabled) c.textPrimary else c.divider
        WebButtonKind.Danger -> if (enabled) c.danger.copy(alpha = 0.45f) else c.divider
        WebButtonKind.Quiet -> Color.Transparent
    }
    val bg = when (kind) {
        WebButtonKind.Default -> if (enabled) c.surface else c.surfaceVariant
        WebButtonKind.Primary -> if (enabled) c.textPrimary else c.surfaceVariant
        WebButtonKind.Danger -> if (enabled) c.surface else c.surfaceVariant
        WebButtonKind.Quiet -> Color.Transparent
    }
    val fg = when {
        !enabled -> c.textDisabled
        kind == WebButtonKind.Primary -> if (c == DarkColors) c.canvas else Color.White
        kind == WebButtonKind.Danger -> c.danger
        kind == WebButtonKind.Quiet -> c.textSecondary
        else -> c.textPrimary
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(if (compact) 30.dp else OriginDimens.buttonHeight),
        shape = RoundedCornerShape(OriginDimens.controlRadius),
        color = bg,
        contentColor = fg,
        border = BorderStroke(0.5.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 8.dp else 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = fg,
                maxLines = 1,
            )
        }
    }
}

/** 输入框（Web shadcn Input）：标签在上，1px 边、6dp 圆角、36dp 高。 */
@Composable
fun WebTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    enabled: Boolean = true,
    locked: Boolean = false,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    suffix: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onFocusLost: (() -> Unit)? = null,
) {
    val c = OriginTheme.colors
    var wasFocused by remember { mutableStateOf(false) }
    Column(modifier) {
        if (label != null) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = c.textSecondary,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(min = OriginDimens.controlHeight),
            shape = RoundedCornerShape(OriginDimens.controlRadius),
            color = if (locked) c.surfaceContainer else c.surface,
            border = BorderStroke(0.5.dp, if (locked) c.rule else c.divider),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(
                            placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textDisabled,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        enabled = enabled && !locked,
                        readOnly = locked,
                        singleLine = singleLine,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = if (enabled) c.textPrimary else c.textDisabled,
                        ),
                        cursorBrush = SolidColor(c.brand),
                        keyboardOptions = keyboardOptions,
                        keyboardActions = keyboardActions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (onFocusLost != null) {
                                    Modifier.onFocusChanged { state ->
                                        if (wasFocused && !state.isFocused) onFocusLost()
                                        wasFocused = state.isFocused
                                    }
                                } else {
                                    Modifier
                                },
                            ),
                    )
                }
                if (suffix != null) {
                    Spacer(Modifier.width(6.dp))
                    Text(suffix, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                }
                trailing?.invoke()
            }
        }
    }
}

/** 下拉选择（Web shadcn Select）：标签 + 1px 边框盒子 + 右侧箭头。 */
@Composable
fun WebSelectField(
    value: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    locked: Boolean = false,
) {
    val c = OriginTheme.colors
    var expanded by remember { mutableStateOf(false) }
    Column(modifier) {
        if (label != null) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = c.textSecondary,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        Box {
            Surface(
                onClick = { if (!locked) expanded = true },
                enabled = !locked,
                modifier = Modifier.fillMaxWidth().height(OriginDimens.controlHeight),
                shape = RoundedCornerShape(OriginDimens.controlRadius),
                color = if (locked) c.surfaceContainer else c.surface,
                border = BorderStroke(0.5.dp, if (locked) c.rule else c.divider),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        value,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (locked) c.textSecondary else c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (!locked) {
                        Icon(
                            Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            tint = c.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = c.surface,
                shape = RoundedCornerShape(OriginDimens.controlRadius),
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                option,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (option == value) c.brand else c.textPrimary,
                            )
                        },
                        onClick = {
                            expanded = false
                            if (option != value) onSelect(option)
                        },
                    )
                }
            }
        }
    }
}

/** 班次药丸（Web .cal-shift / .matrix-cell）：整词显示，4dp 圆角。 */
@Composable
fun WebShiftPill(
    shift: ShiftType,
    modifier: Modifier = Modifier,
    label: String = shift.label,
    fontSize: Int = 11,
) {
    val tone = shiftTone(shift)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(OriginDimens.subRadius))
            .background(tone.bg)
            .padding(vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = tone.ink,
            fontSize = fontSize.sp,
            lineHeight = (fontSize + 3).sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/** 空态灰盒（Web .member-editor-empty / 待办空态）：内嵌浅底 + 居中说明。 */
@Composable
fun WebEmptyBox(text: String, modifier: Modifier = Modifier) {
    val c = OriginTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OriginDimens.controlRadius))
            .background(c.surfaceContainer)
            .padding(vertical = 16.dp, horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
            color = c.textSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

/** 弹层（Web 对话框）：12dp 圆角、白底、标题 + 关闭、内容滚动、右对齐按钮。 */
@Composable
fun WebDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    val c = OriginTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(OriginDimens.dialogRadius),
                color = c.surface,
                border = BorderStroke(0.5.dp, c.divider),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleLarge,
                            color = c.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClick = onDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "关闭", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        content = content,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        content = actions,
                    )
                }
            }
        }
    }
}
