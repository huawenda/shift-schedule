package com.huawenda.shift.ui.overview

import com.huawenda.shift.ui.components.rememberDialogEnterModifier
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.Crossfade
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.huawenda.shift.domain.date.DateUtils
import com.huawenda.shift.domain.model.DayOverride
import com.huawenda.shift.domain.model.DayRecordInput
import com.huawenda.shift.domain.model.ShiftType
import com.huawenda.shift.domain.model.TodoRules
import com.huawenda.shift.domain.rules.LeaveDuration
import com.huawenda.shift.domain.rules.OvertimeRules
import com.huawenda.shift.ui.components.AppButton
import com.huawenda.shift.ui.components.AppButtonKind
import com.huawenda.shift.ui.components.AppDivider
import com.huawenda.shift.ui.components.AppEmptyBox
import com.huawenda.shift.ui.components.AppSegmented
import com.huawenda.shift.ui.components.TextFieldCore
import com.huawenda.shift.ui.components.AppTextField
import com.huawenda.shift.ui.theme.AppDimens
import com.huawenda.shift.ui.theme.AppMotion
import com.huawenda.shift.ui.theme.AppTheme
import com.huawenda.shift.ui.theme.shiftTone

@Composable
internal fun DayEditorDialog(
    memberName: String,
    date: String,
    existing: DayOverride?,
    templateShift: ShiftType?,
    todos: List<com.huawenda.shift.domain.model.Todo>,
    onDismiss: () -> Unit,
    onRestore: () -> Unit,
    onSave: (DayRecordInput) -> Unit,
    onAddTodo: (String) -> Unit,
    onToggleTodo: (String) -> Unit,
    onRemoveTodo: (String) -> Unit,
) {
    val c = AppTheme.colors
    var shift by remember { mutableStateOf(existing?.shift ?: templateShift ?: ShiftType.DAY) }
    // 加班小时以文本保存，支持直接键入；“2”“3.5”这类纯数值在失焦/保存时按规则归一化（0.5h 步进、封顶 24h）
    var overtimeText by remember {
        mutableStateOf(
            existing?.overtimeHours?.takeIf { it > 0 }
                ?.let { OvertimeRules.formatOvertimeHours(it).removeSuffix("h") }
                ?: "",
        )
    }
    val overtime = OvertimeRules.normalizeOvertimeHours(overtimeText)
    var isLegal by remember { mutableStateOf(existing?.isLegal == true) }
    var leaveDuration by remember { mutableStateOf(existing?.leaveDuration ?: LeaveDuration.FULL) }
    // 0 = 班次，1 = 待办（待办改动立即生效，不走保存）
    var tab by remember { mutableIntStateOf(0) }
    var todoText by remember { mutableStateOf("") }
    val canOt = OvertimeRules.canRecordOvertime(shift)
    val canLegal = OvertimeRules.canMarkLegal(shift)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        // 必须在 Dialog 内容内部取 FocusManager，才能清掉该弹窗窗口内的输入焦点
        val focusManager = LocalFocusManager.current
        val enterModifier = rememberDialogEnterModifier()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp).then(enterModifier),
                shape = RoundedCornerShape(16.dp),
                color = c.surface,
                border = BorderStroke(0.5.dp, c.divider),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(memberName, style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp), color = c.textPrimary)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "${date.substring(5, 7)}/${date.substring(8, 10)} · 周${DateUtils.weekdayLabel(date)} · 默认 ${templateShift?.label ?: "-"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textSecondary,
                            )
                        }
                        Box(
                            modifier = Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "关闭", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                    AppDivider()
                    AppSegmented(
                        options = listOf("班次", if (todos.isNotEmpty()) "待办 ${todos.size}" else "待办"),
                        selectedIndex = tab,
                        onSelect = { tab = it },
                        fillWidth = true,
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    )
                    Column(
                        modifier = Modifier
                            // 中段整体（内容区 + 按钮区）固定高度：班次页 258 内容 + 116 按钮区 = 374；编辑已有记录时多一行「恢复默认」约 40
                            // 内容区用 weight(1f) 自适应：待办页按钮区只按单个按钮设计，内容区自动补足，两页签弹层总高始终一致
                            .fillMaxWidth()
                            .height(if (existing != null) 414.dp else 374.dp),
                    ) {
                        Box(Modifier.fillMaxWidth().weight(1f)) {
                        Crossfade(targetState = tab, animationSpec = AppMotion.fadeFast, label = "dayEditorTab") { currentTab ->
                        if (currentTab == 1) {
                            // 待办页：顶部新增输入行，下方列表 / 空态铺满剩余高度
                            Column(Modifier.fillMaxSize().padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AppTextField(
                                    value = todoText,
                                    onValueChange = { if (it.length <= TodoRules.MAX_TODO_TEXT) todoText = it },
                                    modifier = Modifier.weight(1f),
                                    placeholder = "写点什么…",
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = {
                                        if (todoText.isNotBlank()) { onAddTodo(todoText); todoText = "" }
                                    }),
                                )
                                Spacer(Modifier.width(8.dp))
                                AppButton(
                                    text = "添加",
                                    onClick = { if (todoText.isNotBlank()) { onAddTodo(todoText); todoText = "" } },
                                    enabled = todoText.isNotBlank(),
                                    kind = AppButtonKind.Primary,
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            if (todos.isEmpty()) {
                                // 空态铺满剩余高度，与班次页视觉重量一致
                                AppEmptyBox("这一天还没有待办。", Modifier.fillMaxWidth().weight(1f))
                            } else {
                                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                                    AnimatedTodoItems(todos = todos, onToggle = onToggleTodo, onRemove = onRemoveTodo)
                                }
                            }
                            }
                        } else {
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                        // 班次 3×2
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ShiftType.ALL.chunked(3).forEach { rowShifts ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rowShifts.forEach { s ->
                                        val selected = s == shift
                                        val tone = shiftTone(s)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .clip(RoundedCornerShape(AppDimens.controlRadius))
                                                .background(tone.bg)
                                                .clickable {
                                                    shift = s
                                                    if (!OvertimeRules.canRecordOvertime(s)) overtimeText = ""
                                                    if (!OvertimeRules.canMarkLegal(s)) isLegal = false
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                s.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = tone.ink,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            )
                                            if (selected) {
                                                Icon(
                                                    Icons.Filled.Check,
                                                    contentDescription = null,
                                                    tint = tone.ink,
                                                    modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).size(13.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        // 加班 tile（平铺色块）：无论是否可记加班、是否有候选/输入框，
                        // 与法定节假日、事假时长瓦片统一固定 54dp 高
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.surfaceSelected)
                                .padding(horizontal = 12.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (canOt) 4.dp else 0.dp),
                            ) {
                                Text(
                                    "加班",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.textPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                if (!canOt) {
                                    Text(
                                        "${shift.label}不记加班",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.textSecondary,
                                    )
                                } else {
                                    // 候选按钮与输入框同处一行、等宽、同字号
                                    val presets = OvertimeRules.getOvertimePresets(shift, isLegal)
                                    presets.forEach { p ->
                                        val selected = overtimeText.isNotBlank() && overtime == p
                                        Box(
                                            modifier = Modifier
                                                // 加班最大 24h（xx.x），52dp 足够放下「11.5h」，无需均分整行
                                                .width(52.dp)
                                                .height(32.dp)
                                                .clip(RoundedCornerShape(AppDimens.controlRadius))
                                                .background(if (selected) c.brandContainer else c.surface)
                                                .border(
                                                    width = if (selected) 1.dp else 0.5.dp,
                                                    color = if (selected) c.brand else c.divider,
                                                    shape = RoundedCornerShape(AppDimens.controlRadius),
                                                )
                                                .clickable {
                                                    overtimeText = if (selected) {
                                                        ""
                                                    } else {
                                                        OvertimeRules.formatOvertimeHours(p).removeSuffix("h")
                                                    }
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                OvertimeRules.formatOvertimeHours(p),
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontSize = 13.sp,
                                                    lineHeight = 16.sp,
                                                ),
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                color = if (selected) c.brand else c.textPrimary,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                    OvertimeInputField(
                                        value = overtimeText,
                                        onValueChange = { raw -> overtimeText = raw },
                                        onBlur = {
                                            overtimeText = if (overtime > 0) {
                                                OvertimeRules.formatOvertimeHours(overtime).removeSuffix("h")
                                            } else {
                                                ""
                                            }
                                        },
                                        modifier = Modifier.width(52.dp),
                                    )
                                }
                            }
                        }

                        // 法定节假日 tile：仅在可标记的班次（白/夜/白特/夜特/休息）显示；事假不显示
                        if (canLegal) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(c.surfaceSelected)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "法定节假日",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.textPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                AppSegmented(
                                    options = listOf("否", "是"),
                                    selectedIndex = if (isLegal) 1 else 0,
                                    onSelect = { isLegal = it == 1 },
                                )
                            }
                        }

                        if (shift == ShiftType.LEAVE) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(c.surfaceSelected)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("事假时长", style = MaterialTheme.typography.titleSmall, color = c.textPrimary, modifier = Modifier.weight(1f))
                                AppSegmented(
                                    options = listOf("半天 4h", "一天 8h"),
                                    selectedIndex = if (leaveDuration == LeaveDuration.HALF) 0 else 1,
                                    onSelect = { leaveDuration = if (it == 0) LeaveDuration.HALF else LeaveDuration.FULL },
                                )
                            }
                        }
                        }
                        }
                        }
                    }
                        AppDivider()
                        Column(Modifier.fillMaxWidth().background(c.surfaceContainer).padding(16.dp)) {
                        if (tab == 1) {
                            // 待办页底部只有一个按钮，按钮区按单按钮高度设计，内容区自动吃掉多出的高度
                            AppButton(
                                text = "完成",
                                onClick = onDismiss,
                                modifier = Modifier.fillMaxWidth().height(38.dp),
                            )
                        } else {
                            AppButton(
                                text = "保存",
                                onClick = {
                                    onSave(
                                        DayRecordInput(
                                            shift = shift,
                                            overtimeHours = if (canOt && overtime > 0) overtime else null,
                                            isLegal = if (canLegal && isLegal) true else null,
                                            leaveDuration = if (shift == ShiftType.LEAVE) leaveDuration else null,
                                        ),
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().height(38.dp),
                                kind = AppButtonKind.Primary,
                            )
                            Spacer(Modifier.height(8.dp))
                            AppButton(
                                text = "取消",
                                onClick = onDismiss,
                                modifier = Modifier.fillMaxWidth().height(38.dp),
                            )
                            if (existing != null) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "恢复默认",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                    color = c.textSecondary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(AppDimens.controlRadius))
                                        .clickable(onClick = onRestore)
                                        .padding(horizontal = 4.dp, vertical = 8.dp),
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

/** 加班小时输入框：基于统一 TextFieldCore，白底小输入框 + 右侧「h」单位，获焦描品牌边并全选便于直接改写。 */
@Composable
internal fun OvertimeInputField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onBlur: () -> Unit = {},
) {
    val c = AppTheme.colors
    var focused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(AppDimens.controlRadius)
    val valueStyle = MaterialTheme.typography.titleSmall.copy(
        fontSize = 13.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
        color = c.textPrimary,
        textAlign = TextAlign.End,
    )
    Row(
        modifier = modifier
            .height(32.dp)
            .clip(shape)
            .background(c.surface)
            .border(if (focused) 1.dp else 0.5.dp, if (focused) c.brand else c.divider, shape)
            // 整块（含「h」与内边距）都能点击聚焦
            .clickable(interactionSource = interaction, indication = null) { focusRequester.requestFocus() }
            // 52dp 窄框：左右只留 6dp，保证「11.5」+「h」完整显示不被裁掉
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextFieldCore(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            textStyle = valueStyle,
            cursorColor = c.brand,
            placeholder = "0",
            placeholderStyle = valueStyle.copy(color = c.textTertiary),
            placeholderColor = c.textTertiary,
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                imeAction = ImeAction.Done,
            ),
            selectAllOnFocus = true,
            sanitize = ::sanitizeOvertimeInput,
            onFocusLost = onBlur,
            onFocusChange = { focused = it },
            focusRequester = focusRequester,
            contentAlignment = Alignment.CenterEnd,
        )
        Spacer(Modifier.width(1.dp))
        Text(
            "h",
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp, lineHeight = 16.sp),
            fontWeight = FontWeight.Medium,
            color = c.textSecondary,
        )
    }
}

/** 加班输入框清洗：最多两位整数 + 一位小数，只保留数字与第一个小数点。 */
internal fun sanitizeOvertimeInput(raw: String): String {
    val out = StringBuilder()
    var hasDot = false
    var intDigits = 0
    var fracDigits = 0
    for (ch in raw) {
        when {
            ch.isDigit() && !hasDot && intDigits < 2 -> {
                out.append(ch)
                intDigits++
            }
            ch.isDigit() && hasDot && fracDigits < 1 -> {
                out.append(ch)
                fracDigits++
            }
            ch == '.' && !hasDot -> {
                hasDot = true
                out.append(ch)
            }
        }
    }
    return out.toString()
}
