package com.huawenda.shift.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.huawenda.shift.ui.theme.AppDimens
import com.huawenda.shift.ui.theme.AppMotion
import com.huawenda.shift.ui.theme.AppTheme

/** 分段控件（Web .segmented）：1px 边槽 + 墨底白字选中块；选中块在轨道内按选项宽度滑动。 */
@Composable
fun AppSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false,
) {
    val c = AppTheme.colors
    val onSelected = c.onBrand
    val containerHeight = AppDimens.segmentHeight.coerceAtLeast(34.dp)
    val itemHeight = containerHeight - 4.dp
    val selected = selectedIndex.coerceIn(0, options.lastIndex)
    var itemWidths by remember(options.size) { mutableStateOf(IntArray(options.size)) }
    val startPx = itemWidths.take(selected).sum()
    val selectedWidthPx = itemWidths.getOrElse(selected) { 0 }
    Box(
        modifier = modifier
            .height(containerHeight)
            .clip(RoundedCornerShape(AppDimens.controlRadius))
            .border(0.5.dp, c.divider, RoundedCornerShape(AppDimens.controlRadius))
            .background(c.surface)
            .padding(2.dp),
    ) {
        Box(Modifier.height(itemHeight)) {
            // 选中墨块在底层滑动；宽度量出后才挂载，首次进入直接落在选中项、不播入场动画
            Box(Modifier.matchParentSize()) {
                if (selectedWidthPx > 0) {
                    SegmentedIndicator(startPx = startPx, widthPx = selectedWidthPx, color = c.textPrimary)
                }
            }
            Row(
                modifier = (if (fillWidth) Modifier.fillMaxWidth() else Modifier).fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                options.forEachIndexed { index, label ->
                    val isSelected = index == selected
                    val interactionSource = remember { MutableInteractionSource() }
                    Box(
                        modifier = (if (fillWidth) Modifier.weight(1f) else Modifier)
                            .height(itemHeight)
                            .onSizeChanged { size ->
                                if (itemWidths.getOrNull(index) != size.width) {
                                    itemWidths = itemWidths.copyOf().also { it[index] = size.width }
                                }
                            }
                            .clip(RoundedCornerShape(5.dp))
                            // 滑块本身即反馈，不再叠加水波纹
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                            ) { if (!isSelected) onSelect(index) }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val textColor by animateColorAsState(
                            targetValue = if (isSelected) onSelected else c.textSecondary,
                            animationSpec = AppMotion.fadeColorFast,
                            label = "segTextColor",
                        )
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = textColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** 分段控件选中块：位置与宽度共用弹簧 token，跟随选中项实际宽度。 */
@Composable
private fun SegmentedIndicator(startPx: Int, widthPx: Int, color: Color) {
    val density = LocalDensity.current
    val start by animateDpAsState(
        targetValue = with(density) { startPx.toDp() },
        animationSpec = AppMotion.springDefaultDp,
        label = "segIndicatorStart",
    )
    val width by animateDpAsState(
        targetValue = with(density) { widthPx.toDp() },
        animationSpec = AppMotion.springDefaultDp,
        label = "segIndicatorWidth",
    )
    Box(
        modifier = Modifier
            .offset { IntOffset(start.roundToPx(), 0) }
            .width(width)
            .fillMaxHeight()
            .clip(RoundedCornerShape(5.dp))
            .background(color),
    )
}

enum class AppButtonKind { Default, Primary, Danger, Quiet }

/** 按钮（Web .btn）：34dp 高、6dp 圆角、1px 描边；墨底主按钮。 */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: AppButtonKind = AppButtonKind.Default,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val c = AppTheme.colors
    val borderColor = when (kind) {
        AppButtonKind.Default -> if (enabled) c.controlOutline else c.divider
        AppButtonKind.Primary -> if (enabled) c.textPrimary else c.divider
        AppButtonKind.Danger -> if (enabled) c.danger.copy(alpha = 0.45f) else c.divider
        AppButtonKind.Quiet -> Color.Transparent
    }
    val bg = when (kind) {
        AppButtonKind.Default -> if (enabled) c.surface else c.surfaceVariant
        AppButtonKind.Primary -> if (enabled) c.textPrimary else c.surfaceVariant
        AppButtonKind.Danger -> if (enabled) c.surface else c.surfaceVariant
        AppButtonKind.Quiet -> Color.Transparent
    }
    val fg = when {
        !enabled -> c.textDisabled
        kind == AppButtonKind.Primary -> c.onBrand
        kind == AppButtonKind.Danger -> c.danger
        kind == AppButtonKind.Quiet -> c.textSecondary
        else -> c.textPrimary
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(if (compact) 30.dp else AppDimens.buttonHeight),
        shape = RoundedCornerShape(AppDimens.controlRadius),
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
fun AppTextField(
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
    val c = AppTheme.colors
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
        val shape = RoundedCornerShape(AppDimens.controlRadius)
        val borderColor = when {
            showFocus -> c.brand
            locked -> c.rule
            else -> c.divider
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = AppDimens.controlHeight)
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
fun AppSelectField(
    value: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    locked: Boolean = false,
    dialogTitle: String? = null,
) {
    val c = AppTheme.colors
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
        val shape = RoundedCornerShape(AppDimens.controlRadius)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(AppDimens.controlHeight)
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
internal fun SelectOptionSheet(
    title: String,
    options: List<String>,
    selected: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val c = AppTheme.colors
    val gridMode = options.size >= 8 && options.all { it.length <= 4 }
    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val enterModifier = rememberSheetEnterModifier()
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
                    .then(enterModifier)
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
