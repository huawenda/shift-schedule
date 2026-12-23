package com.huawenda.shift.ui.matrix

import com.huawenda.shift.ui.components.rememberDialogEnterModifier
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.huawenda.shift.domain.date.DateUtils
import com.huawenda.shift.domain.model.DayOverride
import com.huawenda.shift.domain.model.ShiftType
import com.huawenda.shift.domain.rules.OvertimeRules
import com.huawenda.shift.ui.components.AppButton
import com.huawenda.shift.ui.components.AppButtonKind
import com.huawenda.shift.ui.components.AppDivider
import com.huawenda.shift.ui.theme.AppDimens
import com.huawenda.shift.ui.theme.AppTheme
import com.huawenda.shift.ui.theme.shiftTone

/** 矩阵改班对话框（Web 居中弹层，仅班次）。 */
@Composable
internal fun MatrixShiftDialog(
    memberName: String,
    date: String,
    existing: DayOverride?,
    template: ShiftType?,
    onDismiss: () -> Unit,
    onRestore: () -> Unit,
    onSave: (ShiftType) -> Unit,
) {
    val c = AppTheme.colors
    var selected by remember { mutableStateOf(existing?.shift ?: template ?: ShiftType.DAY) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
        val enterModifier = rememberDialogEnterModifier()
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().then(enterModifier),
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
                                "${date.substring(5, 7)}/${date.substring(8, 10)} · 周${DateUtils.weekdayLabel(date)} · 默认 ${template?.label ?: "-"}",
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
                    Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ShiftType.ALL.chunked(3).forEach { rowShifts ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rowShifts.forEach { s ->
                                        val isSelected = s == selected
                                        val tone = shiftTone(s)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .clip(RoundedCornerShape(AppDimens.controlRadius))
                                                .background(tone.bg)
                                                .clickable { selected = s },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                s.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = tone.ink,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            )
                                            if (isSelected) {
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
                        val existingHours = existing?.overtimeHours ?: 0.0
                        if (existingHours > 0 && !OvertimeRules.canRecordOvertime(selected)) {
                            Spacer(Modifier.height(12.dp))
                            Surface(shape = RoundedCornerShape(AppDimens.controlRadius), color = c.warningContainer) {
                                Text(
                                    "这天有 +${OvertimeRules.formatOvertimeHours(existingHours)} 加班记录，改为${selected.label}会一并清除。",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                    color = c.onWarningContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                    AppDivider()
                    Column(Modifier.fillMaxWidth().background(c.surfaceContainer).padding(16.dp)) {
                        AppButton(
                            text = "保存",
                            onClick = { onSave(selected) },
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
