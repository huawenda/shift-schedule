package com.huawenda.shift.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.huawenda.shift.data.importing.MemberSheetException
import com.huawenda.shift.data.importing.MemberSheetReader
import com.huawenda.shift.data.io.FileIo
import com.huawenda.shift.domain.importer.MemberImportRules
import com.huawenda.shift.domain.importer.MemberPatternEntry
import com.huawenda.shift.domain.model.Member
import com.huawenda.shift.domain.model.MemberGroup
import com.huawenda.shift.domain.model.Roster
import com.huawenda.shift.domain.model.RosterIds
import com.huawenda.shift.domain.model.orderMembersByGroup
import com.huawenda.shift.domain.pattern.Patterns
import com.huawenda.shift.domain.roster.RosterCommands
import com.huawenda.shift.domain.roster.RosterNormalizer
import com.huawenda.shift.domain.roster.RosterQueries
import com.huawenda.shift.ui.AppViewModel
import com.huawenda.shift.ui.components.WebButton
import com.huawenda.shift.ui.components.WebButtonKind
import com.huawenda.shift.ui.components.WebDialog
import com.huawenda.shift.ui.components.WebDialogNotice
import com.huawenda.shift.ui.components.WebDivider
import com.huawenda.shift.ui.components.WebEmptyBox
import com.huawenda.shift.ui.components.WebSectionHeader
import com.huawenda.shift.ui.components.WebSelectField
import com.huawenda.shift.ui.components.WebTextField
import com.huawenda.shift.ui.components.floatingBottomBarInset
import com.huawenda.shift.ui.theme.OriginDimens
import com.huawenda.shift.ui.theme.OriginTheme
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private const val FILTER_ALL = "__all__"
private const val FILTER_UNGROUPED = "__ungrouped__"

/**
 * 人员配置页：整页 LazyColumn（页头 + 班序 + 成员）。
 * 成员卡本身只负责编辑；排序独立成弹层（[MemberSortDialog]），「全部」页签下不提供排序入口。
 */
@Composable
fun PersonnelTab(
    roster: Roster,
    vm: AppViewModel,
    toast: (String) -> Unit,
    header: @Composable () -> Unit,
) {
    val c = OriginTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    // 内容允许穿过悬浮底栏：底部留出足够内边距
    val barInset = floatingBottomBarInset()

    var filter by rememberSaveable { mutableStateOf(FILTER_ALL) }
    var addOpen by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Member?>(null) }
    var deletingGroup by remember { mutableStateOf<MemberGroup?>(null) }
    var showNewGroup by remember { mutableStateOf(false) }
    var showGroupManage by remember { mutableStateOf(false) }
    var sortDialogOpen by rememberSaveable { mutableStateOf(false) }

    val groups = roster.groups
    val hasUngrouped = roster.members.any { m -> groups.none { it.id == m.groupId } }
    val activeFilter = when {
        filter == FILTER_ALL -> FILTER_ALL
        // 未分组页签只在确实有未分组成员时显示；最后一个未分组成员被删/被移入分组后回退到「全部」
        filter == FILTER_UNGROUPED -> if (hasUngrouped) FILTER_UNGROUPED else FILTER_ALL
        groups.any { it.id == filter } -> filter
        else -> FILTER_ALL
    }
    // 把回退后的结果写回 filter，避免之后再次出现未分组成员时意外跳回未分组页签；
    // 切换页签时关闭排序弹层（弹层只针对打开时所在的分组）
    LaunchedEffect(activeFilter) {
        if (filter != activeFilter) filter = activeFilter
        sortDialogOpen = false
    }
    val sortEnabled = activeFilter != FILTER_ALL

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
            val mapped = cur.members.map { if (it.id == memberId) transform(it) else it }
            cur.copy(
                // 改部门后按分组块重排，保证同组成员连续、页签内顺序可继续调整
                members = orderMembersByGroup(mapped, cur.groups),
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
                            val mergedGroups = current.groups + preview.newGroups.filter { ng -> current.groups.none { it.id == ng.id } }
                            current.copy(
                                members = orderMembersByGroup(current.members + preview.members, mergedGroups),
                                groups = mergedGroups,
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

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = OriginDimens.pageBottomPadding + barInset),
    ) {
        item(key = "settings-page-head") { header() }
        item(key = "pattern-section") { PatternSection(roster, vm, toast) }
        item(key = "member-header") {
            WebSectionHeader(
                title = "成员",
                subtitle = "当前 ${roster.members.size} 位成员 · ${groups.size} 个分组",
                // 始终占住 48×40 的入口位置：仅在分组 / 未分组页签显示「排序」，全部页签只留空位，
                // 避免切换页签时标题区高度变化导致下方成员卡片上下抖动
                trailing = {
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 40.dp)
                            .clip(RoundedCornerShape(OriginDimens.controlRadius))
                            .clickable(enabled = sortEnabled, role = Role.Button) { sortDialogOpen = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (sortEnabled) {
                            Text(
                                "排序",
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                                color = c.brand,
                            )
                        }
                    }
                },
            )
        }
        // 成员卡片的分段：顶部（页签行）、每人一段、底部（新增 / 导入），拼接成一整张连续白卡
        item(key = "member-card-top") {
            MemberCardSegment(first = true, last = false) {
                Column(
                    Modifier.padding(
                        start = OriginDimens.cardPadding,
                        end = OriginDimens.cardPadding,
                        top = OriginDimens.cardPadding,
                        bottom = 10.dp,
                    ),
                ) {
                    // 分组页签（可横向滚动）+ 右侧图标按钮：分组管理（齿轮）/ 新建分组（加号）
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                modifier = Modifier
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
                        }
                        Spacer(Modifier.width(8.dp))
                        if (groups.isNotEmpty()) {
                            GroupIconButton(
                                icon = Icons.Outlined.Settings,
                                contentDescription = "分组管理",
                                primary = false,
                                onClick = { showGroupManage = true },
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        GroupIconButton(
                            icon = Icons.Filled.Add,
                            contentDescription = "新建分组",
                            primary = true,
                            onClick = { showNewGroup = true },
                        )
                    }
                    if (visible.isEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        WebEmptyBox("这里还没有成员")
                    }
                }
            }
        }
        items(visible, key = { it.id }) { member ->
            MemberCardSegment(first = false, last = false) {
                Column(
                    Modifier.padding(
                        start = OriginDimens.cardPadding,
                        end = OriginDimens.cardPadding,
                        bottom = 8.dp,
                    ),
                ) {
                    MemberTile(
                        roster = roster,
                        member = member,
                        isSelf = roster.profile?.memberId == member.id,
                        activeFilter = activeFilter,
                        patternOptions = patternOptions,
                        labelToId = labelToId,
                        groupOptions = groupOptions,
                        onUpdate = { id, transform -> updateMember(id, transform) },
                        onDelete = { deleting = member },
                    )
                }
            }
        }
        item(key = "member-card-bottom") {
            MemberCardSegment(first = false, last = true) {
                Column(
                    Modifier.padding(
                        start = OriginDimens.cardPadding,
                        end = OriginDimens.cardPadding,
                        top = 2.dp,
                        bottom = OriginDimens.cardPadding,
                    ),
                ) {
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
        }
    }

    // 排序弹层：拖拽只在弹层内进行，点「完成」才把新顺序写回成员卡所在列表
    if (sortDialogOpen && sortEnabled) {
        val sortTitle = when (activeFilter) {
            FILTER_UNGROUPED -> "未分组"
            else -> groups.firstOrNull { it.id == activeFilter }?.name ?: "成员"
        }
        MemberSortDialog(
            groupTitle = sortTitle,
            members = visible,
            roster = roster,
            onDismiss = { sortDialogOpen = false },
            onDone = { ordered ->
                sortDialogOpen = false
                val oldIds = visible.map { it.id }
                val newIds = ordered.map { it.id }
                if (newIds != oldIds) {
                    vm.commit { cur ->
                        val byId = cur.members.associateBy { it.id }
                        val block = newIds.toSet()
                        var i = 0
                        val merged = cur.members.map { m ->
                            if (m.id in block) byId[newIds[i++]] ?: m else m
                        }
                        cur.copy(members = merged, updatedAt = System.currentTimeMillis())
                    }
                }
            },
        )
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
                WebDialogNotice(
                    if (count > 0) "会同时删除 TA 名下的 $count 条改班 / 加班记录，不可恢复。" else "TA 名下没有改班记录。",
                    danger = count > 0,
                )
            },
            actions = {
                WebButton("取消", onClick = { deleting = null }, modifier = Modifier.weight(1f).height(40.dp))
                WebButton(
                    "删除",
                    onClick = {
                        vm.commit { RosterCommands.removeMember(it, toDelete.id).roster }
                        deleting = null
                        toast("已删除成员「${toDelete.name}」")
                    },
                    modifier = Modifier.weight(1f).height(40.dp),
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
                    onValueChange = {
                        if (it.length <= 12) {
                            groupName = it
                            error = null
                        }
                    },
                    label = "分组名称",
                    placeholder = "如 生产部",
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Text(error!!, color = c.danger, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
                }
            },
            actions = {
                WebButton("取消", onClick = { showNewGroup = false }, modifier = Modifier.weight(1f).height(40.dp))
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
                    modifier = Modifier.weight(1f).height(40.dp),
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
                val ungroupedCount = roster.members.count { m -> groups.none { it.id == m.groupId } }
                if (groups.isEmpty()) {
                    WebDialogNotice(
                        if (ungroupedCount > 0) "还没有分组。点右上角的「+」新建分组后，可在成员卡的部门框里把未分组成员归入分组。"
                        else "还没有分组。关闭后点右上角的「+」即可新建分组。"
                    )
                }
                groups.forEachIndexed { index, g ->
                    val count = roster.members.count { it.groupId == g.id }
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                g.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = c.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "$count 人",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = c.textSecondary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(c.surfaceContainer)
                                .clickable(role = Role.Button) { renaming = g },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("改名", style = MaterialTheme.typography.labelMedium, color = c.brand)
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(c.surfaceContainer)
                                .clickable(role = Role.Button) { deletingGroup = g },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("删除", style = MaterialTheme.typography.labelMedium, color = c.danger)
                        }
                    }
                    if (index < groups.lastIndex) WebDivider()
                }
                // 未分组作为系统分组列在最后：只展示人数，不可改名或删除
                if (ungroupedCount > 0) {
                    if (groups.isNotEmpty()) WebDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "未分组",
                                style = MaterialTheme.typography.titleSmall,
                                color = c.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "$ungroupedCount 人",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = c.textSecondary,
                            )
                        }
                        Text(
                            "系统分组",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textTertiary,
                        )
                    }
                }
            },
            actions = {
                WebButton("关闭", onClick = { showGroupManage = false }, modifier = Modifier.weight(1f).height(40.dp))
            },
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
                        onValueChange = {
                            if (it.length <= 12) {
                                newName = it
                                err = null
                            }
                        },
                        label = "分组名称",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (err != null) {
                        Text(err!!, color = c.danger, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
                    }
                },
                actions = {
                    WebButton("取消", onClick = { renaming = null }, modifier = Modifier.weight(1f).height(40.dp))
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
                        modifier = Modifier.weight(1f).height(40.dp),
                        kind = WebButtonKind.Primary,
                    )
                },
            )
        }
    }

    // 删除分组确认：组内成员（本人除外）连同改班记录一并删除，不可撤销
    val groupToDelete = deletingGroup
    if (groupToDelete != null) {
        val selfId = roster.profile?.memberId
        val inGroup = roster.members.filter { it.groupId == groupToDelete.id }
        val victims = inGroup.filter { it.id != selfId }
        val victimIds = victims.map { it.id }.toSet()
        val victimOverrides = roster.overrides.count { it.memberId in victimIds }
        val keepsSelf = inGroup.any { it.id == selfId }
        val notice = buildString {
            if (victims.isNotEmpty()) {
                append("组内 ${victims.size} 位成员（不含本人）会连同其 $victimOverrides 条改班记录一并删除，不可恢复。")
            }
            if (keepsSelf) {
                if (isNotEmpty()) append("\n")
                append("本人会保留并转为「未分组」。")
            }
            if (victims.isEmpty() && !keepsSelf) {
                append("这个分组里没有成员，删除后不可恢复。")
            }
        }
        WebDialog(
            title = "删除分组「${groupToDelete.name}」？",
            onDismiss = { deletingGroup = null },
            content = {
                WebDialogNotice(notice, danger = victims.isNotEmpty())
            },
            actions = {
                WebButton("取消", onClick = { deletingGroup = null }, modifier = Modifier.weight(1f).height(40.dp))
                WebButton(
                    "删除",
                    onClick = {
                        val result = RosterCommands.removeGroup(roster, groupToDelete.id)
                        vm.commit { RosterCommands.removeGroup(it, groupToDelete.id).roster }
                        deletingGroup = null
                        toast(
                            "已删除分组「${groupToDelete.name}」" + buildString {
                                if (result.removedMembers.isNotEmpty()) {
                                    append("，同时删除 ${result.removedMembers.size} 位成员及 ${result.removedOverrides} 条记录")
                                }
                                if (result.keptSelf != null) append("，本人已转为未分组")
                            }
                        )
                    },
                    modifier = Modifier.weight(1f).height(40.dp),
                    kind = WebButtonKind.Danger,
                )
            },
        )
    }
}

/** 拼成整张成员白卡的其中一段：仅最上与最下段带圆角，边框只在整卡外沿绘制。 */
@Composable
private fun MemberCardSegment(
    first: Boolean,
    last: Boolean,
    modifier: Modifier = Modifier,
    elevation: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = OriginTheme.colors
    val radius = OriginDimens.cardRadius
    val shape = RoundedCornerShape(
        topStart = if (first) radius else 0.dp,
        topEnd = if (first) radius else 0.dp,
        bottomStart = if (last) radius else 0.dp,
        bottomEnd = if (last) radius else 0.dp,
    )
    Box(modifier.fillMaxWidth().padding(horizontal = OriginDimens.pageMargin)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (elevation > 0.dp) Modifier.shadow(elevation, shape, clip = false) else Modifier)
                .clip(shape)
                .background(c.surface)
                .drawBehind {
                    // 圆角矩形描边向裁剪区外延伸：被裁掉的边不可见，段与段之间不会出现横向接缝线
                    val stroke = 0.5.dp.toPx()
                    val r = radius.toPx()
                    val extend = 4000f
                    val top = if (first) stroke / 2f else -extend
                    val bottom = if (last) size.height - stroke / 2f else size.height + extend
                    drawRoundRect(
                        color = c.divider,
                        topLeft = Offset(stroke / 2f, top),
                        size = Size(size.width - stroke, bottom - top),
                        cornerRadius = CornerRadius(r, r),
                        style = Stroke(width = stroke),
                    )
                },
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun MemberTile(
    roster: Roster,
    member: Member,
    isSelf: Boolean,
    activeFilter: String,
    patternOptions: List<String>,
    labelToId: Map<String, String>,
    groupOptions: List<String>,
    onUpdate: (String, (Member) -> Member) -> Unit,
    onDelete: () -> Unit,
) {
    val c = OriginTheme.colors
    val groups = roster.groups
    val groupName = RosterQueries.groupNameOf(roster, member.groupId)
    val canChangeGroup = groups.isNotEmpty() &&
        (activeFilter == FILTER_ALL || activeFilter == FILTER_UNGROUPED)
    val patternLabel = RosterQueries.patternLabelOf(roster, member) ?: "4F"
    var positionText by rememberSaveable(member.id, member.position) {
        mutableStateOf(member.position ?: "")
    }
    val commitPosition = {
        val next = positionText.trim().ifEmpty { null }
        if (next != member.position) onUpdate(member.id) { it.copy(position = next) }
    }
    // 成员瓦片：平铺色块（不再白卡 + 描边），白色输入控件浮在瓦片上
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.surfaceSelected)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 姓名区占剩余宽度，超长姓名（如历史导入数据）省略，避免把右侧操作挤出屏幕
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    member.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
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
            }
            if (isSelf) {
                // 本人没有删除按钮：留出与「删除」等大的空占位，保证本人瓦片与其余瓦片同高
                Spacer(Modifier.width(48.dp).height(36.dp))
            } else {
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 36.dp)
                        .clip(RoundedCornerShape(OriginDimens.controlRadius))
                        .clickable(role = Role.Button, onClick = onDelete),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "删除",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                        color = c.danger,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        // 班次（班序）/ 岗位 / 部门（分组）：三个框同一行等宽，部门放最右
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WebSelectField(
                value = patternLabel,
                options = patternOptions,
                onSelect = { label ->
                    val patternId = labelToId[label] ?: return@WebSelectField
                    onUpdate(member.id) { it.copy(patternId = patternId) }
                },
                modifier = Modifier.weight(1f),
                locked = isSelf,
                dialogTitle = "选择班序",
            )
            WebTextField(
                value = positionText,
                onValueChange = { if (it.length <= 12) positionText = it },
                modifier = Modifier.weight(1f),
                placeholder = "岗位",
                locked = isSelf,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commitPosition() }),
                onFocusLost = { if (!isSelf) commitPosition() },
            )
            // 部门页签下成员都属于当前分组，不显示部门框；仅在「全部 / 未分组」时显示
            if (canChangeGroup) {
                WebSelectField(
                    value = groupName.ifBlank { "未分组" },
                    options = groupOptions,
                    onSelect = { label ->
                        val groupId = groups.firstOrNull { it.name == label }?.id
                        onUpdate(member.id) { it.copy(groupId = groupId) }
                    },
                    modifier = Modifier.weight(1f),
                    dialogTitle = "选择分组",
                )
            }
        }
    }
}

/**
 * 排序弹层：拖拽只在弹层内进行，人员一行一人、压缩高度；
 * 点「完成」把排好的顺序交回调用方（由调用方写回成员卡列表），取消/关闭则丢弃。
 */
@Composable
private fun MemberSortDialog(
    groupTitle: String,
    members: List<Member>,
    roster: Roster,
    onDismiss: () -> Unit,
    onDone: (List<Member>) -> Unit,
) {
    val c = OriginTheme.colors
    // 弹层内的预览顺序：每次打开时取当时的分组顺序
    val list = remember { mutableStateListOf<Member>().apply { addAll(members) } }
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val fromId = from.key as? String ?: return@rememberReorderableLazyListState
        val toId = to.key as? String ?: return@rememberReorderableLazyListState
        val fromIndex = list.indexOfFirst { it.id == fromId }
        val toIndex = list.indexOfFirst { it.id == toId }
        if (fromIndex < 0 || toIndex < 0 || fromIndex == toIndex) return@rememberReorderableLazyListState
        list.add(toIndex, list.removeAt(fromIndex))
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
                shape = RoundedCornerShape(20.dp),
                color = c.surface,
                border = BorderStroke(0.5.dp, c.divider),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    // 头部：标题 + 分组与人数 + 圆形关闭钮
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("调整顺序", style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "$groupTitle · ${list.size} 人",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textSecondary,
                            )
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
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(max = 420.dp),
                    ) {
                        itemsIndexed(list, key = { _, m -> m.id }) { index, member ->
                            ReorderableItem(state = reorderState, key = member.id) { isDragging ->
                                Column(Modifier.fillMaxWidth()) {
                                    SortRow(
                                        member = member,
                                        isSelf = roster.profile?.memberId == member.id,
                                        meta = listOfNotNull(
                                            RosterQueries.patternLabelOf(roster, member),
                                            member.position?.takeIf { it.isNotBlank() },
                                        ).joinToString(" · "),
                                        isDragging = isDragging,
                                        dragHandleModifier = Modifier.draggableHandle(),
                                    )
                                    if (index < list.lastIndex) {
                                        WebDivider(Modifier.padding(start = 20.dp))
                                    }
                                }
                            }
                        }
                    }
                    WebDivider()
                    // 底部操作栏：取消丢弃本次调整，完成把新顺序写回列表
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(c.surfaceContainer)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WebButton("取消", onClick = onDismiss, modifier = Modifier.weight(1f).height(40.dp))
                        WebButton(
                            "完成",
                            onClick = { onDone(list.toList()) },
                            modifier = Modifier.weight(1f).height(40.dp),
                            kind = WebButtonKind.Primary,
                        )
                    }
                }
            }
        }
    }
}

/** 排序弹层中的单行成员：姓名 +（本人）+ 班序·岗位 + 拖动柄，高度压缩到 42dp。 */
@Composable
private fun SortRow(
    member: Member,
    isSelf: Boolean,
    meta: String,
    isDragging: Boolean,
    dragHandleModifier: Modifier,
) {
    val c = OriginTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .background(if (isDragging) c.surfaceSelected else c.surface)
            .padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                member.name,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                color = c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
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
        }
        if (meta.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Text(
                meta,
                style = MaterialTheme.typography.labelSmall,
                color = c.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 110.dp),
            )
        }
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(8.dp))
                .then(dragHandleModifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Menu,
                contentDescription = "按住拖动调整顺序",
                tint = if (isDragging) c.brand else c.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** 分组操作图标按钮：主操作（新建分组）品牌浅蓝底，次操作（分组管理）浅灰底，32dp 圆角方块。 */
@Composable
private fun GroupIconButton(
    icon: ImageVector,
    contentDescription: String,
    primary: Boolean,
    onClick: () -> Unit,
) {
    val c = OriginTheme.colors
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (primary) c.brandContainer else c.surfaceContainer)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (primary) c.brand else c.textSecondary,
            modifier = Modifier.size(18.dp),
        )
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
            WebButton("取消", onClick = onDismiss, modifier = Modifier.weight(1f).height(40.dp))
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
                modifier = Modifier.weight(1f).height(40.dp),
                kind = WebButtonKind.Primary,
            )
        },
    )
}
