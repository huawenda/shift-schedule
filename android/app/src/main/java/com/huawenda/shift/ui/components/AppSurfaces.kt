package com.huawenda.shift.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.huawenda.shift.ui.theme.AppDimens
import com.huawenda.shift.ui.theme.AppTheme
import com.huawenda.shift.ui.theme.shiftTone

/** 卡片（Web .card-surface）：白底 + 1px 边 + 10dp 圆角，无投影。 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(AppDimens.cardPadding),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = AppTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppDimens.cardRadius),
        color = c.surface,
        border = BorderStroke(0.5.dp, c.divider),
        contentColor = c.textPrimary,
    ) {
        Column(modifier = Modifier.padding(padding), content = content)
    }
}

/** 卡内分隔线（1px，--border）。 */
@Composable
fun AppDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier, thickness = 0.5.dp, color = AppTheme.colors.divider)
}

/** 班次药丸（Web .cal-shift / .matrix-cell）：整词显示，4dp 圆角。 */
@Composable
fun AppShiftPill(
    shift: ShiftType,
    modifier: Modifier = Modifier,
    label: String = shift.label,
    fontSize: Int = 11,
) {
    val tone = shiftTone(shift)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(AppDimens.subRadius))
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
fun AppEmptyBox(text: String, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppDimens.controlRadius))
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
fun AppDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
    actions: @Composable RowScope.() -> Unit,
    subtitle: String? = null,
) {
    val c = AppTheme.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        // 必须在 Dialog 内容内部取 FocusManager，才能清掉该弹窗窗口内的输入焦点
        val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
        val enterModifier = rememberDialogEnterModifier()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp).then(enterModifier),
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
                    AppDivider()
                    // 内容区：超高时在弹层内滚动
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        content = content,
                    )
                    AppDivider()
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
fun AppDialogNotice(
    text: String,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
) {
    val c = AppTheme.colors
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
    return navBottom + AppDimens.floatingBarBottom + AppDimens.floatingBarHeight + AppDimens.floatingBarTop
}

/**
 * 底栏下方渐隐：从悬浮胶囊顶部略上方（中线往上多 28dp）开始，一直到屏幕最下沿；
 * 自胶囊上缘起内容便逐渐变淡，越往下越接近画布色。
 */
@Composable
fun BottomBarBottomFade(modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val strip = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
        AppDimens.floatingBarBottom + AppDimens.floatingBarHeight / 2 + 28.dp
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(strip)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to c.canvas.copy(alpha = 0f),
                        0.55f to c.canvas.copy(alpha = 0.5f),
                        1f to c.canvas,
                    ),
                ),
            ),
    )
}
