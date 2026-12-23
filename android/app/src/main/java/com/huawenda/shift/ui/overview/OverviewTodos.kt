package com.huawenda.shift.ui.overview

import kotlinx.coroutines.delay
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Column
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.AnimatedVisibility
import com.huawenda.shift.ui.theme.AppMotion
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huawenda.shift.domain.date.DateUtils
import com.huawenda.shift.domain.model.Roster
import com.huawenda.shift.domain.model.Todo
import com.huawenda.shift.domain.model.TodoRules
import com.huawenda.shift.domain.period.Period
import com.huawenda.shift.ui.components.AppCard
import com.huawenda.shift.ui.components.AppDivider
import com.huawenda.shift.ui.components.AppEmptyBox
import com.huawenda.shift.ui.theme.AppDimens
import com.huawenda.shift.ui.theme.AppTheme
import com.huawenda.shift.ui.theme.todoToneBg
import com.huawenda.shift.ui.theme.todoToneInk

@Composable
internal fun TodoCard(
    roster: Roster,
    period: Period,
    onToggle: (String) -> Unit,
) {
    val c = AppTheme.colors
    val dateSet = remember(period) { period.dates.toSet() }
    val periodTodos = remember(roster, period) { roster.todos.filter { it.date in dateSet } }
    val todos = remember(periodTodos) { TodoRules.groupTodosByDate(periodTodos) }
    val summary = remember(periodTodos) { TodoRules.summarizeTodos(periodTodos) }

    AppCard(modifier = Modifier.padding(horizontal = AppDimens.pageMargin)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("待办", style = MaterialTheme.typography.titleLarge, color = c.textPrimary, modifier = Modifier.weight(1f))
            Text(
                if (summary.total == 0) "本月暂无" else "${summary.total} 项 · ${summary.pending} 项未完成",
                style = MaterialTheme.typography.labelMedium,
                color = c.textSecondary,
            )
        }
        Spacer(Modifier.height(8.dp))
        AppDivider()
        Spacer(Modifier.height(12.dp))
        if (todos.isEmpty()) {
            AppEmptyBox("这个月还没有待办。")
        } else {
            todos.forEach { group ->
                Text(
                    "${group.date.substring(5, 7)}月${group.date.substring(8, 10)}日 周${DateUtils.weekdayLabel(group.date)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textSecondary,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                )
                AnimatedTodoItems(todos = group.todos, onToggle = onToggle, onRemove = null)
            }
        }
    }
}

/**
 * 待办列表：新增项淡入 + 纵向展开，删除项淡出 + 纵向收起（`fadeFast` + `springDefault`）。
 * 删除时外部数据已移除该项，本组件保留旧项直到退场动效播完再移出组合。
 */
@Composable
internal fun AnimatedTodoItems(
    todos: List<Todo>,
    onToggle: (String) -> Unit,
    onRemove: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val showing = remember { mutableStateListOf<Todo>().apply { addAll(todos) } }
    val leaving = remember { mutableStateListOf<String>() }
    LaunchedEffect(todos) {
        val ids = todos.map { it.id }.toSet()
        // 保留顺序：已有项刷新内容，新项追加在末尾
        val merged = mutableListOf<Todo>()
        showing.forEach { old ->
            merged.add(todos.firstOrNull { it.id == old.id } ?: old)
        }
        todos.forEach { t -> if (merged.none { it.id == t.id }) merged.add(t) }
        showing.clear()
        showing.addAll(merged)
        // 已从数据中删除的项标记为退场，等动效播完再移除
        merged.forEach { t -> if (t.id !in ids && t.id !in leaving) leaving.add(t.id) }
        if (leaving.isNotEmpty()) {
            delay(260)
            showing.removeAll { it.id in leaving && todos.none { t -> t.id == it.id } }
            leaving.clear()
        }
    }
    Column(modifier = modifier) {
        showing.forEach { todo ->
            key(todo.id) {
                val visible = todos.any { it.id == todo.id }
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(AppMotion.fadeFast) +
                        expandVertically(animationSpec = AppMotion.springSize, expandFrom = Alignment.Top),
                    exit = fadeOut(AppMotion.fadeFast) +
                        shrinkVertically(animationSpec = AppMotion.springSize, shrinkTowards = Alignment.Top),
                ) {
                    TodoRow(todo = todo, onToggle = onToggle, onRemove = onRemove)
                }
            }
        }
    }
}

/** 单条待办：圆形勾选 + 色底文字；`onRemove` 为空时（待办卡片）不显示删除按钮。 */
@Composable
internal fun TodoRow(
    todo: com.huawenda.shift.domain.model.Todo,
    onToggle: (String) -> Unit,
    onRemove: ((String) -> Unit)?,
) {
    val c = AppTheme.colors
    val checkBg by animateColorAsState(
        targetValue = if (todo.done) c.brand else Color.Transparent,
        animationSpec = AppMotion.fadeColorFast,
        label = "todoCheckBg",
    )
    val checkBorder by animateColorAsState(
        targetValue = if (todo.done) c.brand else c.controlOutline,
        animationSpec = AppMotion.fadeColorFast,
        label = "todoCheckBorder",
    )
    val checkScale by animateFloatAsState(
        targetValue = if (todo.done) 1f else 0.55f,
        animationSpec = AppMotion.springFast,
        label = "todoCheckScale",
    )
    val checkAlpha by animateFloatAsState(
        targetValue = if (todo.done) 1f else 0f,
        animationSpec = AppMotion.fadeFast,
        label = "todoCheckAlpha",
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .padding(end = 8.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(checkBg)
                .border(1.5.dp, checkBorder, CircleShape)
                .clickable { onToggle(todo.id) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Check,
                contentDescription = if (todo.done) "已完成" else "未完成",
                tint = c.onBrand,
                modifier = Modifier.size(13.dp).graphicsLayer {
                    scaleX = checkScale
                    scaleY = checkScale
                    alpha = checkAlpha
                },
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(todoToneBg(todo.tone))
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Text(
                todo.text,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                color = todoToneInk(todo.tone),
                textDecoration = if (todo.done) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onRemove != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable { onRemove(todo.id) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Close, contentDescription = "删除待办", tint = c.textSecondary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

// ───────────────────────────── 统计 ─────────────────────────────
