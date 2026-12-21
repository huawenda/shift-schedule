package com.huawenda.shift.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huawenda.shift.domain.model.Roster
import com.huawenda.shift.domain.model.ShiftType
import com.huawenda.shift.domain.pattern.CustomPattern
import com.huawenda.shift.domain.pattern.CustomPatternDraft
import com.huawenda.shift.domain.pattern.MAX_CUSTOM_PATTERNS
import com.huawenda.shift.domain.pattern.PATTERN_CYCLE_LENGTH
import com.huawenda.shift.domain.pattern.Patterns
import com.huawenda.shift.domain.roster.RosterCommands
import com.huawenda.shift.domain.roster.RosterQueries
import com.huawenda.shift.ui.AppViewModel
import com.huawenda.shift.ui.components.WebButton
import com.huawenda.shift.ui.components.WebButtonKind
import com.huawenda.shift.ui.components.WebCard
import com.huawenda.shift.ui.components.WebDialog
import com.huawenda.shift.ui.components.WebDialogNotice
import com.huawenda.shift.ui.components.WebSectionHeader
import com.huawenda.shift.ui.components.WebTextField
import com.huawenda.shift.ui.theme.OriginDimens
import com.huawenda.shift.ui.theme.OriginTheme
import com.huawenda.shift.ui.theme.shiftTone

/** 24 格色条（只读预览用） */
@Composable
fun PatternStrip(shifts: List<ShiftType>, cell: Dp = 5.dp, gap: Dp = 1.dp) {
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        shifts.chunked(12).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEach { s ->
                    Box(Modifier.size(cell).clip(RoundedCornerShape(1.dp)).background(shiftTone(s).bg))
                }
            }
        }
    }
}

/** 班序区（复刻 Web 移动端）：内置 20 条只读 + 自建班序卡片 + 新建按钮。 */
@Composable
fun PatternSection(roster: Roster, vm: AppViewModel, toast: (String) -> Unit) {
    val c = OriginTheme.colors
    var expandedBuiltin by rememberSaveable { mutableStateOf(false) }
    var previewBuiltin by remember { mutableStateOf<String?>(null) }
    var viewingCustomId by remember { mutableStateOf<String?>(null) }
    var editorTarget by remember { mutableStateOf<CustomPattern?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<CustomPattern?>(null) }
    val self = RosterQueries.getSelf(roster)

    WebSectionHeader(title = "班序")
    Column(Modifier.padding(horizontal = OriginDimens.pageMargin)) {
        WebCard {
            // 内置只读行
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(OriginDimens.controlRadius))
                    .border(0.5.dp, c.divider, RoundedCornerShape(OriginDimens.controlRadius))
                    .clickable { expandedBuiltin = !expandedBuiltin }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "内置 20 条只读班序",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = c.textSecondary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    if (expandedBuiltin) "收起" else "展开 ›",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                    color = c.brand,
                )
            }
            if (expandedBuiltin) {
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Patterns.BUILTIN_PATTERNS.chunked(4).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { p ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(OriginDimens.controlRadius))
                                        .background(c.surfaceContainer)
                                        .clickable { previewBuiltin = p.id }
                                        .padding(6.dp),
                                ) {
                                    Text(p.id, style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = c.textPrimary)
                                    Spacer(Modifier.height(4.dp))
                                    PatternStrip(p.shifts, cell = 3.dp)
                                }
                            }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                "自建班序 ${roster.patterns.size} / $MAX_CUSTOM_PATTERNS",
                style = MaterialTheme.typography.labelMedium,
                color = c.textSecondary,
            )
            Spacer(Modifier.height(8.dp))

            if (roster.patterns.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.surfaceContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "还没有自建班序",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = c.textSecondary,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    roster.patterns.forEach { pattern ->
                        val used = roster.members.count { it.patternId == pattern.id }
                        val viewing = viewingCustomId == pattern.id
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            color = c.surface,
                            border = BorderStroke(0.5.dp, c.divider),
                        ) {
                            Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(pattern.name, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                        Text("24 格 · $used 人使用", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                                    }
                                    Text(
                                        if (viewing) "收起" else "查看",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.brand,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .clickable { viewingCustomId = if (viewing) null else pattern.id }
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                    )
                                    Text(
                                        "编辑",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.brand,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .clickable { editorTarget = pattern }
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                    )
                                    Text(
                                        "删除",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.danger,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .clickable { deleting = pattern }
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                    )
                                }
                                if (viewing) {
                                    Spacer(Modifier.height(8.dp))
                                    PatternGridReadOnly(pattern.shifts)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            WebButton("新建班序", onClick = { creating = true })
        }
    }

    // 内置班序详情
    val previewId = previewBuiltin
    if (previewId != null) {
        val pattern = Patterns.BUILTIN_PATTERNS.firstOrNull { it.id == previewId }
        if (pattern != null) {
            WebDialog(
                title = "内置班序 $previewId",
                onDismiss = { previewBuiltin = null },
                subtitle = "24 天循环 · 只读",
                content = { PatternGridReadOnly(pattern.shifts) },
                actions = {
                    WebButton("关闭", onClick = { previewBuiltin = null }, modifier = Modifier.weight(1f).height(40.dp))
                },
            )
        }
    }

    if (creating || editorTarget != null) {
        PatternEditorDialog(
            existing = editorTarget,
            existingPatterns = roster.patterns,
            onDismiss = { creating = false; editorTarget = null },
            onSave = { pattern ->
                vm.commit { RosterCommands.upsertPattern(it, pattern) }
                creating = false
                editorTarget = null
                toast("已保存班序「${pattern.name}」")
            },
        )
    }

    val toDelete = deleting
    if (toDelete != null) {
        val usage = RosterCommands.patternUsage(roster, toDelete.id)
        var typed by remember(toDelete.id) { mutableStateOf("") }
        val isSelfPattern = self?.patternId == toDelete.id
        WebDialog(
            title = "删除班序「${toDelete.name}」？",
            onDismiss = { deleting = null },
            content = {
                if (isSelfPattern) {
                    WebDialogNotice(
                        "本人正挂在这条班序上，请先到「个人资料」换到别的班序。",
                        danger = true,
                    )
                } else {
                    WebDialogNotice(
                        "会连带删除挂在上面的人及其改班记录：${usage.members.size} 位成员、${usage.overrides} 条记录。",
                        danger = usage.members.isNotEmpty() || usage.overrides > 0,
                    )
                    Spacer(Modifier.height(12.dp))
                    WebTextField(
                        value = typed,
                        onValueChange = { typed = it },
                        label = "输入班序名字「${toDelete.name}」",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            actions = {
                WebButton("取消", onClick = { deleting = null }, modifier = Modifier.weight(1f).height(40.dp))
                WebButton(
                    "删除",
                    onClick = {
                        val result = RosterCommands.removePattern(roster, toDelete.id)
                        if (result.blocked == null) {
                            vm.commit { RosterCommands.removePattern(it, toDelete.id).roster }
                            toast("已删除班序「${toDelete.name}」")
                        } else {
                            toast(if (result.blocked == "self") "本人所在班序不能删除" else "内置班序只读")
                        }
                        deleting = null
                    },
                    modifier = Modifier.weight(1f).height(40.dp),
                    enabled = !isSelfPattern && typed.trim() == toDelete.name,
                    kind = WebButtonKind.Danger,
                )
            },
        )
    }
}

@Composable
fun PatternGridReadOnly(shifts: List<ShiftType>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        shifts.chunked(12).forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEachIndexed { colIndex, s ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(shiftTone(s).bg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(s.short, color = shiftTone(s).ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PatternEditorDialog(
    existing: CustomPattern?,
    existingPatterns: List<CustomPattern>,
    onDismiss: () -> Unit,
    onSave: (CustomPattern) -> Unit,
) {
    val c = OriginTheme.colors
    var name by remember { mutableStateOf(existing?.name ?: "") }
    val shifts = remember { mutableStateListOf<ShiftType>().apply { addAll(existing?.shifts ?: Patterns.createBlankCustomPattern().shifts) } }
    var selected by remember { mutableIntStateOf(0) }
    var errors by remember { mutableStateOf(emptyList<String>()) }

    WebDialog(
        title = if (existing == null) "新建班序" else "编辑班序",
        onDismiss = onDismiss,
        content = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                WebTextField(
                    value = name,
                    onValueChange = { if (it.length <= 12) name = it },
                    label = "班序名称",
                    placeholder = "如 甲班",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                shifts.chunked(12).forEachIndexed { rowIndex, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(vertical = 2.dp)) {
                        row.forEachIndexed { colIndex, s ->
                            val index = rowIndex * 12 + colIndex
                            val isSel = index == selected
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(shiftTone(s).bg)
                                    .then(
                                        if (isSel) Modifier.border(1.5.dp, c.textPrimary, RoundedCornerShape(6.dp)) else Modifier,
                                    )
                                    .clickable { selected = index },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(s.short, color = shiftTone(s).ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Patterns.PATTERN_SHIFT_OPTIONS.forEach { option ->
                        val tone = shiftTone(option)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(tone.bg)
                                .clickable {
                                    shifts[selected] = option
                                    if (selected < PATTERN_CYCLE_LENGTH - 1) selected += 1
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(option.label, color = tone.ink, style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp), maxLines = 1)
                        }
                    }
                }
                if (errors.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    errors.forEach { Text(it, color = c.danger, style = MaterialTheme.typography.labelMedium) }
                }
            }
        },
        actions = {
            WebButton("取消", onClick = onDismiss, modifier = Modifier.weight(1f).height(40.dp))
            WebButton(
                "保存",
                onClick = {
                    val trimmed = name.trim()
                    val draft = CustomPatternDraft(existing?.id, trimmed, shifts.toList())
                    errors = Patterns.validateCustomPattern(draft, existingPatterns)
                    if (errors.isEmpty()) {
                        val pattern = CustomPattern(existing?.id ?: Patterns.createCustomPatternId(), trimmed, shifts.toList())
                        onSave(pattern)
                    }
                },
                modifier = Modifier.weight(1f).height(40.dp),
                kind = WebButtonKind.Primary,
            )
        },
    )
}
