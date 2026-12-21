package com.huawenda.shift.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow

/**
 * 全应用统一的文本输入内核（WebTextField / OriginTextField / 加班小时输入框都基于它）：
 * - 焦点状态统一上报（`onFocusChange`）并在失焦时回调 `onFocusLost`
 * - `selectAllOnFocus`：获焦时全选旧值，直接输入即可覆盖
 * - `sanitize`：输入过滤 + 光标归位到末尾
 * - 占位文案与输入内容统一在 `decorationBox` 内叠放
 *
 * 清焦（点击空白处）由页面 / 弹层根容器统一调用 `focusManager.clearFocus()` 处理。
 */
@Composable
fun TextFieldCore(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    textStyle: TextStyle,
    cursorColor: Color,
    placeholder: String? = null,
    placeholderStyle: TextStyle = textStyle,
    placeholderColor: Color = Color.Unspecified,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    selectAllOnFocus: Boolean = false,
    sanitize: ((String) -> String)? = null,
    onFocusLost: (() -> Unit)? = null,
    onFocusChange: ((Boolean) -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    contentAlignment: Alignment = Alignment.CenterStart,
) {
    val effectivePlaceholderColor = if (placeholderColor == Color.Unspecified) textStyle.color else placeholderColor
    var wasFocused by remember { mutableStateOf(false) }
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    // 外部值变化（点候选按钮、失焦规范化）时同步回输入框
    if (field.text != value) {
        field = TextFieldValue(value, TextRange(value.length))
    }

    val coreModifier = (if (focusRequester != null) modifier.focusRequester(focusRequester) else modifier)
        .onFocusChanged { state ->
            if (selectAllOnFocus && !wasFocused && state.isFocused && field.text.isNotEmpty()) {
                field = field.copy(selection = TextRange(0, field.text.length))
            }
            if (wasFocused && !state.isFocused) onFocusLost?.invoke()
            wasFocused = state.isFocused
            onFocusChange?.invoke(state.isFocused)
        }

    BasicTextField(
        value = field,
        onValueChange = { raw ->
            val cleaned = sanitize?.invoke(raw.text) ?: raw.text
            if (cleaned != field.text) {
                field = TextFieldValue(cleaned, TextRange(cleaned.length))
                onValueChange(cleaned)
            } else if (raw.text == field.text) {
                // 仅光标 / 选区移动
                field = raw
            }
        },
        enabled = enabled,
        readOnly = readOnly,
        singleLine = singleLine,
        textStyle = textStyle,
        cursorBrush = SolidColor(cursorColor),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        modifier = coreModifier,
        decorationBox = { inner ->
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = contentAlignment,
            ) {
                if (field.text.isEmpty() && placeholder != null) {
                    Text(
                        placeholder,
                        style = placeholderStyle,
                        color = effectivePlaceholderColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                inner()
            }
        },
    )
}
