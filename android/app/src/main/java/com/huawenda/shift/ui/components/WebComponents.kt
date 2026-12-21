package com.huawenda.shift.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
    // 顶栏白色背景向上延伸到状态栏区域，状态栏与应用顶栏同色
    Column(modifier.fillMaxWidth().background(c.surface).statusBarsPadding()) {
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
    var focused by remember { mutableStateOf(false) }
    val showFocus = focused && enabled && !locked
    Column(modifier) {
        if (label != null) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = c.textSecondary,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        // 直接 Box + background/border 画圆角框：不用 Surface 的 clip 图层，列表里每张成员卡可少 3 个 graphicsLayer
        val shape = RoundedCornerShape(OriginDimens.controlRadius)
        val borderColor = when {
            showFocus -> c.brand
            locked -> c.rule
            else -> c.divider
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = OriginDimens.controlHeight)
                .background(if (locked) c.surfaceContainer else c.surface, shape)
                .border(if (showFocus) 1.dp else 0.5.dp, borderColor, shape),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextFieldCore(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.weight(1f),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = if (enabled) c.textPrimary else c.textDisabled,
                    ),
                    cursorColor = c.brand,
                    placeholder = placeholder,
                    placeholderStyle = MaterialTheme.typography.bodyMedium,
                    placeholderColor = c.textDisabled,
                    enabled = enabled && !locked,
                    readOnly = locked,
                    singleLine = singleLine,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    onFocusLost = onFocusLost,
                    onFocusChange = { focused = it },
                )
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
    dialogTitle: String? = null,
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
        val shape = RoundedCornerShape(OriginDimens.controlRadius)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(OriginDimens.controlHeight)
                .background(if (locked) c.surfaceContainer else c.surface, shape)
                .border(0.5.dp, if (locked) c.rule else c.divider, shape)
                .clickable(enabled = !locked, role = Role.Button) { expanded = true },
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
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
    }
    if (expanded) {
        SelectOptionSheet(
            title = dialogTitle ?: label ?: "选择",
            options = options,
            selected = value,
            onDismiss = { expanded = false },
            onSelect = { option ->
                expanded = false
                if (option != value) onSelect(option)
            },
        )
    }
}

/**
 * 选择器弹层（底部抽屉）：选项多且短（如 20+ 条班序 4A–4X）用 4 列瓦片网格；
 * 选项较少或文本较长（如分组）用单列列表并带勾选标记。点选即生效并关闭。
 */
@Composable
private fun SelectOptionSheet(
    title: String,
    options: List<String>,
    selected: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val c = OriginTheme.colors
    val gridMode = options.size >= 8 && options.all { it.length <= 4 }
    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures(onTap = { onDismiss() }) },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    // 吞掉弹层内部空白处的点击，避免穿透到遮罩触发关闭
                    .pointerInput(Unit) { detectTapGestures(onTap = {}) },
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = c.surface,
                border = BorderStroke(0.5.dp, c.divider),
            ) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
                    // 顶部拖拽指示条
                    Box(
                        Modifier
                            .padding(top = 8.dp)
                            .align(Alignment.CenterHorizontally)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(c.divider),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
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
                                .background(c.surfaceContainer)
                                .clickable(role = Role.Button, onClick = onDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "关闭",
                                tint = c.textSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = c.divider)
                    if (gridMode) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 340.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            options.chunked(4).forEach { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    row.forEach { option ->
                                        val isSelected = option == selected
                                        val shape = RoundedCornerShape(10.dp)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .clip(shape)
                                                .background(if (isSelected) c.brandContainer else c.surfaceContainer)
                                                .border(
                                                    if (isSelected) 1.dp else 0.5.dp,
                                                    if (isSelected) c.brand else c.divider,
                                                    shape,
                                                )
                                                .clickable(role = Role.Button) { onSelect(option) },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                option,
                                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                                                color = if (isSelected) c.brand else c.textPrimary,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 380.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            options.forEachIndexed { index, option ->
                                val isSelected = option == selected
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(role = Role.Button) { onSelect(option) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        option,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                                        color = if (isSelected) c.brand else c.textPrimary,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (isSelected) {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = "已选中",
                                            tint = c.brand,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                if (index < options.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        thickness = 0.5.dp,
                                        color = c.divider,
                                    )
                                }
                            }
                        }
                    }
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
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = fontSize.sp,
                lineHeight = (fontSize + 3).sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            color = tone.ink,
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

/** 弹层：20dp 大圆角、固定头尾 + 可滚动内容，全屏遮罩 + 键盘避让；深色/浅色统一走 token。 */
@Composable
fun WebDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
    actions: @Composable RowScope.() -> Unit,
    subtitle: String? = null,
) {
    val c = OriginTheme.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        // 必须在 Dialog 内容内部取 FocusManager，才能清掉该弹窗窗口内的输入焦点
        val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
                shape = RoundedCornerShape(20.dp),
                color = c.surface,
                border = BorderStroke(0.5.dp, c.divider),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    // 头部：标题（+ 可选副标题）+ 圆形关闭钮
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                title,
                                style = MaterialTheme.typography.titleLarge,
                                color = c.textPrimary,
                            )
                            if (subtitle != null) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    subtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.textSecondary,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(c.surfaceContainer)
                                .clickable(role = Role.Button, onClick = onDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "关闭",
                                tint = c.textSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    WebDivider()
                    // 内容区：超高时在弹层内滚动
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        content = content,
                    )
                    WebDivider()
                    // 底部操作栏：按钮等宽拆分（调用方传 Modifier.weight(1f)）
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(c.surfaceContainer)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        content = actions,
                    )
                }
            }
        }
    }
}

/** 弹窗内提示块：浅灰/淡红底圆角块，替代直接堆在弹层上的裸文字。 */
@Composable
fun WebDialogNotice(
    text: String,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
) {
    val c = OriginTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (danger) c.dangerContainer else c.surfaceContainer)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 20.sp),
            color = if (danger) c.danger else c.textSecondary,
        )
    }
}


/** 底部悬浮导航栏占用的总高度：手势条 + 悬浮胶囊 + 上下留白。 */
@Composable
fun floatingBottomBarInset(): Dp {
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return navBottom + OriginDimens.floatingBarBottom + OriginDimens.floatingBarHeight + OriginDimens.floatingBarTop
}

/**
 * 底部渐隐遮罩：页面内容可以滚到悬浮导航栏下面（穿过底部栏），
 * 在导航栏上沿之前的 26dp 内由透明渐隐到画布色，栏体及以下为不透明画布色，避免内容从栏边缘生硬露出。
 */
@Composable
fun BottomBarFadeScrim(modifier: Modifier = Modifier) {
    val c = OriginTheme.colors
    val barTotal = floatingBottomBarInset()
    val fade = 26.dp
    val total = barTotal + fade
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(total)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to c.canvas.copy(alpha = 0f),
                        fade / total to c.canvas,
                        1f to c.canvas,
                    ),
                ),
            ),
    )
}
