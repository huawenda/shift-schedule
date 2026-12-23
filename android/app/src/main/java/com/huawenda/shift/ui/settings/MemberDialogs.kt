package com.huawenda.shift.ui.settings

import com.huawenda.shift.ui.theme.AppMotion
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import com.huawenda.shift.ui.components.rememberDialogEnterModifier
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.huawenda.shift.domain.model.Member
import com.huawenda.shift.domain.model.MemberGroup
import com.huawenda.shift.domain.model.Roster
import com.huawenda.shift.domain.roster.RosterQueries
import com.huawenda.shift.ui.components.AppButton
import com.huawenda.shift.ui.components.AppButtonKind
import com.huawenda.shift.ui.components.AppDialog
import com.huawenda.shift.ui.components.AppDivider
import com.huawenda.shift.ui.components.AppSelectField
import com.huawenda.shift.ui.components.AppTextField
import com.huawenda.shift.ui.theme.AppDimens
import com.huawenda.shift.ui.theme.AppTheme
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * 排序弹层：拖拽只在弹层内进行，人员一行一人、压缩高度；
 * 点「完成」把排好的顺序交回调用方（由调用方写回成员卡列表），取消/关闭则丢弃。
 */
@Composable
internal fun MemberSortDialog(
    groupTitle: String,
    members: List<Member>,
    roster: Roster,
    onDismiss: () -> Unit,
    onDone: (List<Member>) -> Unit,
) {
    val c = AppTheme.colors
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
        val enterModifier = rememberDialogEnterModifier()
        Box(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp).then(enterModifier),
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
                    AppDivider()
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
                                    )
                                    if (index < list.lastIndex) {
                                        AppDivider(Modifier.padding(start = 20.dp))
                                    }
                                }
                            }
                        }
                    }
                    AppDivider()
                    // 底部操作栏：取消丢弃本次调整，完成把新顺序写回列表
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(c.surfaceContainer)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppButton("取消", onClick = onDismiss, modifier = Modifier.weight(1f).height(40.dp))
                        AppButton(
                            "完成",
                            onClick = { onDone(list.toList()) },
                            modifier = Modifier.weight(1f).height(40.dp),
                            kind = AppButtonKind.Primary,
                        )
                    }
                }
            }
        }
    }
}

/** 排序弹层中的单行成员：姓名 +（本人）+ 班序·岗位 + 拖动柄，高度压缩到 42dp。 */
@Composable
internal fun ReorderableCollectionItemScope.SortRow(
    member: Member,
    isSelf: Boolean,
    meta: String,
    isDragging: Boolean,
) {
    val c = AppTheme.colors
    val lift by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = AppMotion.springFast,
        label = "sortLift",
    )
    val rowBg by animateColorAsState(
        targetValue = if (isDragging) c.surfaceSelected else c.surface,
        animationSpec = AppMotion.fadeColorFast,
        label = "sortRowBg",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .graphicsLayer {
                val s = 1f + 0.02f * lift
                scaleX = s
                scaleY = s
                shadowElevation = 6.dp.toPx() * lift
                shape = RoundedCornerShape(8.dp)
                clip = false
            }
            .background(rowBg)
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
                        .clip(RoundedCornerShape(AppDimens.markRadius))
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
                .draggableHandle(),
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

@Composable
internal fun MemberAddDialog(
    patternOptions: List<String>,
    groupOptions: List<String>,
    initialGroupId: String?,
    groups: List<MemberGroup>,
    onDismiss: () -> Unit,
    onSave: (name: String, patternLabel: String, position: String, groupId: String?) -> List<String>,
) {
    val c = AppTheme.colors
    var name by remember { mutableStateOf("") }
    var pattern by remember { mutableStateOf("4F") }
    var position by remember { mutableStateOf("") }
    var groupLabel by remember { mutableStateOf(groups.firstOrNull { it.id == initialGroupId }?.name ?: "未分组") }
    var errors by remember { mutableStateOf(emptyList<String>()) }

    AppDialog(
        title = "添加成员",
        onDismiss = onDismiss,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(
                    value = name,
                    onValueChange = { if (it.length <= 12) name = it },
                    label = "姓名",
                    placeholder = "成员姓名",
                    modifier = Modifier.fillMaxWidth(),
                )
                AppSelectField(value = pattern, options = patternOptions, onSelect = { pattern = it }, label = "班序", modifier = Modifier.fillMaxWidth())
                AppTextField(
                    value = position,
                    onValueChange = { if (it.length <= 12) position = it },
                    label = "岗位（可选）",
                    placeholder = "如 班长 / 主操",
                    modifier = Modifier.fillMaxWidth(),
                )
                AppSelectField(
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
            AppButton("取消", onClick = onDismiss, modifier = Modifier.weight(1f).height(40.dp))
            AppButton(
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
                kind = AppButtonKind.Primary,
            )
        },
    )
}
