package com.huawenda.shift.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huawenda.shift.data.importing.MemberSheetException
import com.huawenda.shift.data.importing.MemberSheetReader
import com.huawenda.shift.data.io.FileIo
import com.huawenda.shift.domain.importer.MemberImportRules
import com.huawenda.shift.domain.importer.MemberPatternEntry
import com.huawenda.shift.domain.model.Member
import com.huawenda.shift.domain.model.MemberGroup
import com.huawenda.shift.domain.model.Roster
import com.huawenda.shift.domain.model.RosterIds
import com.huawenda.shift.domain.pattern.Patterns
import com.huawenda.shift.domain.roster.RosterCommands
import com.huawenda.shift.domain.roster.RosterNormalizer
import com.huawenda.shift.domain.roster.RosterQueries
import com.huawenda.shift.ui.AppViewModel
import com.huawenda.shift.ui.components.WebButton
import com.huawenda.shift.ui.components.WebButtonKind
import com.huawenda.shift.ui.components.WebCard
import com.huawenda.shift.ui.components.WebDialog
import com.huawenda.shift.ui.components.WebDivider
import com.huawenda.shift.ui.components.WebEmptyBox
import com.huawenda.shift.ui.components.WebSectionHeader
import com.huawenda.shift.ui.components.WebSelectField
import com.huawenda.shift.ui.components.WebTextField
import com.huawenda.shift.ui.theme.OriginDimens
import com.huawenda.shift.ui.theme.OriginTheme
import kotlinx.coroutines.launch

private const val FILTER_ALL = "__all__"
private const val FILTER_UNGROUPED = "__ungrouped__"

/** 成员区（复刻 Web 移动端）：分组页签 + 每人一张可内联编辑的成员卡。 */
@Composable
fun MemberSection(roster: Roster, vm: AppViewModel, toast: (String) -> Unit) {
    val c = OriginTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var filter by remember { mutableStateOf(FILTER_ALL) }
    var addOpen by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Member?>(null) }
    var showNewGroup by remember { mutableStateOf(false) }
    var showGroupManage by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(false) }

    val groups = roster.groups
    val hasUngrouped = roster.members.any { m -> groups.none { it.id == m.groupId } }
    val activeFilter = when {
        filter == FILTER_ALL || filter == FILTER_UNGROUPED -> filter
        groups.any { it.id == filter } -> filter
        else -> FILTER_ALL
    }
    val visible = when (activeFilter) {
        FILTER_ALL -> roster.members
        FILTER_UNGROUPED -> roster.members.filter { m -> groups.none { it.id == m.groupId } }
        else -> roster.members.filter { it.groupId == activeFilter }
    }
    val patternById = remember(roster.patterns) {
        Patterns.BUILTIN_PATTERNS.associate { it.id to it.id } + roster.patterns.associate { it.id to it.name }
    }
    val patternOptions = remember(roster.patterns) { patternById.values.toList() }
    val labelToId = remember(roster.patterns) { patternById.entries.associate { it.value to it.key } }
    val groupOptions = remember(groups) { listOf("未分组") + groups.map { it.name } }

    fun updateMember(memberId: String, transform: (Member) -> Member) {
        vm.commit { cur ->
            cur.copy(
                members = cur.members.map { if (it.id == memberId) transform(it) else it },
                updatedAt = System.currentTimeMillis(),
            )
        }
    }

    // 批量导入（Excel / CSV）
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val bytes = FileIo.readBytes(context.contentResolver, uri)
                    val fileName = FileIo.displayName(context.contentResolver, uri)
                    val read = MemberSheetReader.read(fileName, bytes)
                    val patterns = Patterns.BUILTIN_PATTERN_IDS.map { MemberPatternEntry(it, it) } +
                        roster.patterns.map { MemberPatternEntry(it.id, it.name) }
                    val defaultGroup = if (activeFilter == FILTER_ALL || activeFilter == FILTER_UNGROUPED) null else activeFilter
                    val preview = MemberImportRules.mergeImportedMembers(
                        people = read.people,
                        existingNames = roster.members.map { it.name },
                        patterns = patterns,
                        defaultPatternId = "4F",
                        existingGroups = roster.groups,
                        defaultGroupId = defaultGroup,
                    )
                    if (preview.members.isNotEmpty()) {
                        vm.commit { current ->
                            current.copy(
                                members = current.members + preview.members,
                                groups = current.groups + preview.newGroups,
                                updatedAt = System.currentTimeMillis(),
                            )
                        }
                        filter = FILTER_ALL
                    }
                    toast(MemberImportRules.describeImport(preview.copy(blankRows = read.blankRows)))
                } catch (e: MemberSheetException) {
                    toast(e.message ?: "导入失败")
                } catch (e: java.lang.Exception) {
                    toast(e.message ?: "导入失败")
                }
            }
        }
    }

    WebSectionHeader(
        title = "成员",
        subtitle = "当前 ${roster.members.size} 位成员 · ${groups.size} 个分组",
        trailing = {
            Text(
                if (sortMode) "完成" else "排序",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = c.brand,
                modifier = Modifier
                    .clip(RoundedCornerShape(OriginDimens.controlRadius))
                    .clickable { sortMode = !sortMode }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        },
    )

    Column(Modifier.padding(horizontal = OriginDimens.pageMargin)) {
        WebCard {
            // 分组页签 + 新建分组
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.surfaceContainer)
                        .horizontalScroll(rememberScrollState())
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val totalCount = roster.members.size
                    MemberTab("全部", totalCount, activeFilter == FILTER_ALL) { filter = FILTER_ALL }
                    groups.forEach { g ->
                        val count = roster.members.count { it.groupId == g.id }
                        MemberTab(g.name, count, activeFilter == g.id) { filter = g.id }
                    }
                    if (hasUngrouped) {
                        val count = roster.members.count { m -> groups.none { it.id == m.groupId } }
                        MemberTab("未分组", count, activeFilter == FILTER_UNGROUPED) { filter = FILTER_UNGROUPED }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    "+ 新建分组",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                    color = c.textSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(OriginDimens.controlRadius))
                        .clickable { showNewGroup = true }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                )
            }
            if (groups.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text(
                        "分组管理",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(OriginDimens.controlRadius))
                            .clickable { showGroupManage = true }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            if (visible.isEmpty()) {
                WebEmptyBox("这里还没有成员")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    visible.forEach { member ->
                        val isSelf = roster.profile?.memberId == member.id
                        val groupName = RosterQueries.groupNameOf(roster, member.groupId)
                        val canChangeGroup = groups.isNotEmpty() &&
                            (activeFilter == FILTER_ALL || activeFilter == FILTER_UNGROUPED)
                        val patternLabel = RosterQueries.patternLabelOf(roster, member) ?: "4F"
                        var positionText by remember(member.id, member.position) {
                            mutableStateOf(member.position ?: "")
                        }
                        val commitPosition = {
                            val next = positionText.trim().ifEmpty { null }
                            if (next != member.position) updateMember(member.id) { it.copy(position = next) }
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(OriginDimens.cardRadius),
                            color = c.surface,
                            border = BorderStroke(0.5.dp, c.divider),
                        ) {
                            Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        member.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                                        color = c.textPrimary,
                                        maxLines = 1,
                                    )
                                    if (isSelf) {
                                        Spacer(Modifier.width(5.dp))
                                        Box(
                                            Modifier
                                                .clip(RoundedCornerShape(OriginDimens.markRadius))
                                                .background(c.brandContainer)
                                                .padding(horizontal = 4.dp),
                                        ) {
                                            Text("本人", fontSize = 10.sp, lineHeight = 15.sp, color = c.brand, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    if (canChangeGroup) {
                                        WebSelectField(
                                            value = groupName.ifBlank { "未分组" },
                                            options = groupOptions,
                                            onSelect = { label ->
                                                val groupId = groups.firstOrNull { it.name == label }?.id
                                                updateMember(member.id) { it.copy(groupId = groupId) }
                                            },
                                            modifier = Modifier.width(96.dp),
                                            locked = sortMode,
                                        )
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    if (sortMode) {
                                        val canUp = canMove(roster, member.id, -1)
                                        val canDown = canMove(roster, member.id, 1)
                                        Text(
                                            "↑",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (canUp) c.brand else c.textDisabled,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .clickable(enabled = canUp) { moveMember(vm, roster, member.id, -1) }
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                        Text(
                                            "↓",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (canDown) c.brand else c.textDisabled,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .clickable(enabled = canDown) { moveMember(vm, roster, member.id, 1) }
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    } else if (!isSelf) {
                                        Text(
                                            "删除",
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                                            color = c.danger,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(OriginDimens.controlRadius))
                                                .clickable { deleting = member }
                                                .padding(horizontal = 6.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    WebSelectField(
                                        value = patternLabel,
                                        options = patternOptions,
                                        onSelect = { label ->
                                            val patternId = labelToId[label] ?: return@WebSelectField
                                            updateMember(member.id) { it.copy(patternId = patternId) }
                                        },
                                        modifier = Modifier.weight(1f),
                                        locked = isSelf || sortMode,
                                    )
                                    WebTextField(
                                        value = positionText,
                                        onValueChange = { if (it.length <= 12) positionText = it },
                                        modifier = Modifier.weight(1f),
                                        placeholder = "岗位",
                                        locked = isSelf || sortMode,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(onDone = { commitPosition() }),
                                        onFocusLost = { if (!isSelf && !sortMode) commitPosition() },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WebButton("添加成员", onClick = { addOpen = true })
                WebButton(
                    "从 Excel 导入",
                    onClick = {
                        importLauncher.launch(
                            arrayOf(
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "text/csv", "text/comma-separated-values", "text/plain", "*/*",
                            ),
                        )
                    },
                )
            }
        }
    }

    // 添加成员
    if (addOpen) {
        MemberAddDialog(
            patternOptions = patternOptions,
            groupOptions = listOf("未分组") + groups.map { it.name },
            initialGroupId = activeFilter.takeIf { it != FILTER_ALL && it != FILTER_UNGROUPED },
            groups = groups,
            onDismiss = { addOpen = false },
            onSave = { name, patternLabelValue, position, groupId ->
                val patternId = labelToId[patternLabelValue] ?: "4F"
                val errors = vm.addMember(name, patternId, position, groupId)
                if (errors.isEmpty()) {
                    addOpen = false
                    toast("已添加成员「${name.trim()}」")
                }
                errors
            },
        )
    }

    // 删除成员确认
    val toDelete = deleting
    if (toDelete != null) {
        val count = RosterCommands.countOverrides(roster, toDelete.id)
        WebDialog(
            title = "删除成员「${toDelete.name}」？",
            onDismiss = { deleting = null },
            content = {
                Text(
                    if (count > 0) "会同时删除 TA 名下的 $count 条改班 / 加班记录，不可恢复。" else "TA 名下没有改班记录。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary,
                )
            },
            actions = {
                WebButton("取消", onClick = { deleting = null })
                WebButton(
                    "删除",
                    onClick = {
                        vm.commit { RosterCommands.removeMember(it, toDelete.id).roster }
                        deleting = null
                        toast("已删除成员「${toDelete.name}」")
                    },
                    kind = WebButtonKind.Danger,
                )
            },
        )
    }

    // 新建分组
    if (showNewGroup) {
        var groupName by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        WebDialog(
            title = "新建分组",
            onDismiss = { showNewGroup = false },
            content = {
                WebTextField(
                    value = groupName,
                    onValueChange = { if (it.length <= 12) groupName = it },
                    label = "分组名称",
                    placeholder = "如 生产部",
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Text(error!!, color = c.danger, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
                }
            },
            actions = {
                WebButton("取消", onClick = { showNewGroup = false })
                WebButton(
                    "创建",
                    onClick = {
                        val err = RosterNormalizer.validateGroupName(groupName, roster.groups)
                        if (err != null) {
                            error = err
                        } else {
                            vm.commit { RosterCommands.upsertGroup(it, MemberGroup(RosterIds.createGroupId(), groupName.trim())) }
                            showNewGroup = false
                        }
                    },
                    kind = WebButtonKind.Primary,
                )
            },
        )
    }

    // 分组管理
    if (showGroupManage) {
        var renaming by remember { mutableStateOf<MemberGroup?>(null) }
        WebDialog(
            title = "分组管理",
            onDismiss = { showGroupManage = false },
            content = {
                if (groups.isEmpty()) Text("还没有分组", color = c.textSecondary, style = MaterialTheme.typography.bodyMedium)
                groups.forEach { g ->
                    val count = roster.members.count { it.groupId == g.id }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${g.name}（$count 人）", modifier = Modifier.weight(1f), color = c.textPrimary, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "改名",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.brand,
                            modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable { renaming = g }.padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                        Text(
                            "删除",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.danger,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    val result = RosterCommands.removeGroup(roster, g.id)
                                    vm.commit { RosterCommands.removeGroup(it, g.id).roster }
                                    toast("已删除分组「${g.name}」" + if (result.ungroupedMembers.isNotEmpty()) "，${result.ungroupedMembers.size} 人变为未分组" else "")
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                }
            },
            actions = { WebButton("关闭", onClick = { showGroupManage = false }) },
        )
        val target = renaming
        if (target != null) {
            var newName by remember(target.id) { mutableStateOf(target.name) }
            var err by remember { mutableStateOf<String?>(null) }
            WebDialog(
                title = "重命名分组",
                onDismiss = { renaming = null },
                content = {
                    WebTextField(
                        value = newName,
                        onValueChange = { if (it.length <= 12) newName = it },
                        label = "分组名称",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (err != null) {
                        Text(err!!, color = c.danger, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
                    }
                },
                actions = {
                    WebButton("取消", onClick = { renaming = null })
                    WebButton(
                        "保存",
                        onClick = {
                            val e = RosterNormalizer.validateGroupName(newName, roster.groups, target.id)
                            if (e != null) {
                                err = e
                            } else {
                                vm.commit { RosterCommands.upsertGroup(it, target.copy(name = newName.trim())) }
                                renaming = null
                            }
                        },
                        kind = WebButtonKind.Primary,
                    )
                },
            )
        }
    }
}

@Composable
private fun MemberTab(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val c = OriginTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) c.surface else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) c.textPrimary else c.textSecondary,
            maxLines = 1,
        )
        Spacer(Modifier.width(5.dp))
        Text("$count", style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = c.textTertiary)
    }
}

private fun groupKeyOf(roster: Roster, member: Member): String? {
    val gid = member.groupId ?: return null
    return if (roster.groups.any { it.id == gid }) gid else null
}

private fun canMove(roster: Roster, memberId: String, delta: Int): Boolean {
    val list = roster.members
    val i = list.indexOfFirst { it.id == memberId }
    val j = i + delta
    if (i < 0 || j !in list.indices) return false
    return groupKeyOf(roster, list[i]) == groupKeyOf(roster, list[j])
}

private fun moveMember(vm: AppViewModel, roster: Roster, memberId: String, delta: Int) {
    if (!canMove(roster, memberId, delta)) return
    val list = roster.members.toMutableList()
    val i = list.indexOfFirst { it.id == memberId }
    val j = i + delta
    val tmp = list[i]; list[i] = list[j]; list[j] = tmp
    vm.commit { it.copy(members = list.toList(), updatedAt = System.currentTimeMillis()) }
}

@Composable
private fun MemberAddDialog(
    patternOptions: List<String>,
    groupOptions: List<String>,
    initialGroupId: String?,
    groups: List<MemberGroup>,
    onDismiss: () -> Unit,
    onSave: (name: String, patternLabel: String, position: String, groupId: String?) -> List<String>,
) {
    val c = OriginTheme.colors
    var name by remember { mutableStateOf("") }
    var pattern by remember { mutableStateOf("4F") }
    var position by remember { mutableStateOf("") }
    var groupLabel by remember { mutableStateOf(groups.firstOrNull { it.id == initialGroupId }?.name ?: "未分组") }
    var errors by remember { mutableStateOf(emptyList<String>()) }

    WebDialog(
        title = "添加成员",
        onDismiss = onDismiss,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WebTextField(
                    value = name,
                    onValueChange = { if (it.length <= 12) name = it },
                    label = "姓名",
                    placeholder = "成员姓名",
                    modifier = Modifier.fillMaxWidth(),
                )
                WebSelectField(value = pattern, options = patternOptions, onSelect = { pattern = it }, label = "班序", modifier = Modifier.fillMaxWidth())
                WebTextField(
                    value = position,
                    onValueChange = { if (it.length <= 12) position = it },
                    label = "岗位（可选）",
                    placeholder = "如 班长 / 主操",
                    modifier = Modifier.fillMaxWidth(),
                )
                WebSelectField(
                    value = groupLabel,
                    options = groupOptions,
                    onSelect = { groupLabel = it },
                    label = "分组",
                    modifier = Modifier.fillMaxWidth(),
                )
                errors.forEach { Text(it, color = c.danger, style = MaterialTheme.typography.labelMedium) }
            }
        },
        actions = {
            WebButton("取消", onClick = onDismiss)
            WebButton(
                "保存",
                onClick = {
                    errors = onSave(
                        name,
                        pattern,
                        position,
                        if (groupLabel == "未分组") null else groups.firstOrNull { it.name == groupLabel }?.id,
                    )
                },
                kind = WebButtonKind.Primary,
            )
        },
    )
}
