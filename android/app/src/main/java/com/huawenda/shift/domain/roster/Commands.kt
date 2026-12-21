package com.huawenda.shift.domain.roster

import com.huawenda.shift.domain.model.*
import com.huawenda.shift.domain.pattern.CustomPattern
import com.huawenda.shift.domain.pattern.Patterns
import com.huawenda.shift.domain.rules.LeaveDuration
import com.huawenda.shift.domain.rules.LeaveRules
import com.huawenda.shift.domain.rules.OvertimeRules
import kotlin.random.Random

data class AddMemberResult(val roster: Roster, val errors: List<String> = emptyList()) {
    val ok: Boolean get() = errors.isEmpty()
}

data class RemoveMemberResult(val roster: Roster, val removedOverrides: Int)

data class RemoveGroupResult(
    val roster: Roster,
    /** 随分组一并删除的成员（不含本人） */
    val removedMembers: List<String>,
    val removedOverrides: Int,
    /** 本人若在该分组内会被保留并转为未分组；不在则为 null */
    val keptSelf: String?,
)

data class PatternUsage(val members: List<String>, val overrides: Int)

data class RemovePatternResult(
    val roster: Roster,
    val removedMembers: List<String>,
    val removedOverrides: Int,
    /** "builtin" | "self" | null */
    val blocked: String?,
)

object RosterCommands {
    private fun now(): Long = System.currentTimeMillis()

    /**
     * 写入某人某天的整天内容。
     * 删除条件：`班次 == 模板 && 无加班 && 无法定 && 非 4h 事假` 才删除记录。
     */
    fun applyDayRecord(roster: Roster, memberId: String, date: String, input: DayRecordInput): Roster {
        val member = RosterQueries.findMember(roster, memberId) ?: return roster
        val key = overrideKey(memberId, date)
        val rest = roster.overrides.filter { overrideKey(it.memberId, it.date) != key }
        val templateShift = RosterQueries.getTemplateShift(roster, member, date)
        val extra = OvertimeRules.sanitizeOvertime(input.shift, input.overtimeHours, input.isLegal)
        val leave = LeaveRules.sanitizeLeave(input.shift.label, input.leaveDuration)
        val sameAsTemplate = input.shift == templateShift
        val hasExtra = (extra.overtimeHours ?: 0.0) > 0 || extra.isLegal == true || leave == LeaveDuration.HALF
        if (sameAsTemplate && !hasExtra) return roster.copy(overrides = rest, updatedAt = now())
        val record = DayOverride(
            memberId = memberId,
            date = date,
            shift = input.shift,
            overtimeHours = extra.overtimeHours,
            isLegal = extra.isLegal,
            leaveDuration = if (leave == LeaveDuration.HALF) leave else null,
        )
        return roster.copy(overrides = rest + record, updatedAt = now())
    }

    fun restoreDay(roster: Roster, memberId: String, date: String): Roster {
        val key = overrideKey(memberId, date)
        val kept = roster.overrides.filter { overrideKey(it.memberId, it.date) != key }
        if (kept.size == roster.overrides.size) return roster
        return roster.copy(overrides = kept, updatedAt = now())
    }

    /** 只改班次（矩阵弹层用）；不支持的加班 / 法定会被一并清掉 */
    fun applyShiftEdit(roster: Roster, memberId: String, date: String, shift: ShiftType?): Roster {
        val member = RosterQueries.findMember(roster, memberId) ?: return roster
        if (shift == null) return restoreDay(roster, memberId, date)
        val existing = RosterQueries.getDayRecord(roster, memberId, date)
        val keepOvertime = if (OvertimeRules.canRecordOvertime(shift)) existing?.overtimeHours else null
        val keepLegal = if (OvertimeRules.canMarkLegal(shift)) existing?.isLegal else null
        val keepLeave = if (shift == ShiftType.LEAVE) existing?.leaveDuration else null
        return applyDayRecord(roster, memberId, date, DayRecordInput(shift, keepOvertime, keepLegal, keepLeave))
    }

    // ------------------------------------------------------------ 待办

    fun addTodo(roster: Roster, date: String, text: String, random: Random = Random.Default): Roster {
        val body = text.trim()
        if (body.isEmpty()) return roster
        val previousTone = roster.todos.lastOrNull()?.tone
        val todo = Todo(
            id = TodoRules.createTodoId(),
            date = date,
            text = body,
            tone = TodoRules.pickTodoTone(previousTone, random),
            done = false,
            createdAt = now(),
        )
        return roster.copy(todos = TodoRules.sortTodos(roster.todos + todo), updatedAt = now())
    }

    fun toggleTodo(roster: Roster, todoId: String): Roster {
        if (roster.todos.none { it.id == todoId }) return roster
        return roster.copy(
            todos = roster.todos.map { if (it.id == todoId) it.copy(done = !it.done) else it },
            updatedAt = now(),
        )
    }

    fun removeTodo(roster: Roster, todoId: String): Roster {
        if (roster.todos.none { it.id == todoId }) return roster
        return roster.copy(todos = roster.todos.filter { it.id != todoId }, updatedAt = now())
    }

    // ------------------------------------------------------------ 成员

    /**
     * 新增一位成员：校验姓名（必填 / ≤12 字 / 不与本人或同事重名，忽略大小写）、人数上限、班序有效、岗位长度。
     * 成功后落到所属分组块末尾，不改动其他成员相对顺序。
     */
    fun addMember(
        roster: Roster,
        name: String,
        patternId: String,
        position: String? = null,
        groupId: String? = null,
    ): AddMemberResult {
        val trimmed = name.trim()
        val errors = ArrayList<String>()
        if (trimmed.isEmpty()) errors.add("请填写姓名")
        if (trimmed.length > 12) errors.add("姓名请控制在 12 个字以内")
        if (roster.members.size >= MAX_MEMBERS) errors.add("成员不能超过 $MAX_MEMBERS 人")
        if (trimmed.isNotEmpty()) {
            val key = memberNameKey(trimmed)
            val selfId = roster.profile?.memberId
            val self = roster.members.firstOrNull { it.id == selfId }
            val clash = roster.members.firstOrNull { it.id != selfId && memberNameKey(it.name) == key }
            when {
                self != null && memberNameKey(self.name) == key ->
                    errors.add("「$trimmed」与本人同名，请换一个 —— 否则矩阵里分不清哪一行是你")
                clash != null -> errors.add("「$trimmed」已经存在")
            }
        }
        if (!Patterns.resolvePatterns(roster.patterns).has(patternId)) {
            errors.add("「$trimmed」还没有选班序")
        }
        val pos = position?.trim().orEmpty()
        if (pos.length > 12) errors.add("岗位请控制在 12 个字以内")
        if (errors.isNotEmpty()) return AddMemberResult(roster, errors)
        val member = Member(
            id = RosterIds.createMemberId(),
            name = trimmed,
            patternId = patternId,
            position = pos.ifEmpty { null },
            groupId = groupId?.takeIf { gid -> roster.groups.any { it.id == gid } },
        )
        return AddMemberResult(
            roster.copy(
                members = orderMembersByGroup(roster.members + member, roster.groups),
                updatedAt = now(),
            ),
        )
    }

    /** 修改某位成员的字段；改分组后按分组块重排，保持同组成员连续 */
    fun updateMember(roster: Roster, memberId: String, transform: (Member) -> Member): Roster {
        val mapped = roster.members.map { if (it.id == memberId) transform(it) else it }
        if (mapped == roster.members) return roster
        return roster.copy(members = orderMembersByGroup(mapped, roster.groups), updatedAt = now())
    }

    /** 按给定 id 顺序重排这些成员（未列出的成员位置不动）；顺序无变化时原样返回 */
    fun reorderMembers(roster: Roster, orderedIds: List<String>): Roster {
        val byId = roster.members.associateBy { it.id }
        val ids = orderedIds.filter { it in byId }
        if (ids.isEmpty() || ids.toSet().size != ids.size) return roster
        var i = 0
        val merged = roster.members.map { m -> if (m.id in ids) byId.getValue(ids[i++]) else m }
        if (merged == roster.members) return roster
        return roster.copy(members = merged, updatedAt = now())
    }

    fun removeMember(roster: Roster, memberId: String): RemoveMemberResult {
        val kept = roster.overrides.filter { it.memberId != memberId }
        return RemoveMemberResult(
            roster.copy(
                members = roster.members.filter { it.id != memberId },
                overrides = kept,
                updatedAt = now(),
            ),
            roster.overrides.size - kept.size,
        )
    }

    fun countOverrides(roster: Roster, memberId: String): Int = roster.overrides.count { it.memberId == memberId }

    private fun groupKeyOf(roster: Roster, member: Member): String? {
        val gid = member.groupId ?: return null
        return if (roster.groups.any { it.id == gid }) gid else null
    }

    /** 只允许同组块内与相邻成员交换；跨组 / 越界一律拒绝 */
    fun canMoveMember(roster: Roster, memberId: String, delta: Int): Boolean {
        if (delta == 0) return false
        val list = roster.members
        val i = list.indexOfFirst { it.id == memberId }
        val j = i + delta
        if (i < 0 || j !in list.indices) return false
        return groupKeyOf(roster, list[i]) == groupKeyOf(roster, list[j])
    }

    /** 与相邻成员交换一位；不满足 [canMoveMember] 时原样返回 */
    fun moveMember(roster: Roster, memberId: String, delta: Int): Roster {
        if (!canMoveMember(roster, memberId, delta)) return roster
        val list = roster.members.toMutableList()
        val i = list.indexOfFirst { it.id == memberId }
        val j = i + delta
        val tmp = list[i]
        list[i] = list[j]
        list[j] = tmp
        return roster.copy(members = list, updatedAt = now())
    }

    // ------------------------------------------------------------ 分组

    fun upsertGroup(roster: Roster, group: MemberGroup): Roster {
        val exists = roster.groups.any { it.id == group.id }
        val groups = if (exists) roster.groups.map { if (it.id == group.id) group else it } else roster.groups + group
        return roster.copy(groups = groups, updatedAt = now())
    }

    /**
     * 删除分组：组内成员（除本人外）连同其改班记录一并删除；本人保留并转为未分组。
     */
    fun removeGroup(roster: Roster, groupId: String): RemoveGroupResult {
        if (roster.groups.none { it.id == groupId }) return RemoveGroupResult(roster, emptyList(), 0, null)
        val selfId = roster.profile?.memberId
        val inGroup = roster.members.filter { it.groupId == groupId }
        val victims = inGroup.filter { it.id != selfId }
        val victimIds = victims.map { it.id }.toSet()
        val keptSelf = inGroup.firstOrNull { it.id == selfId }
        val members = roster.members
            .filter { it.id !in victimIds }
            .map { if (it.id == selfId && it.groupId == groupId) it.copy(groupId = null) else it }
        val keptOverrides = roster.overrides.filter { it.memberId !in victimIds }
        val groups = roster.groups.filter { it.id != groupId }
        return RemoveGroupResult(
            roster.copy(
                groups = groups,
                members = orderMembersByGroup(members, groups),
                overrides = keptOverrides,
                updatedAt = now(),
            ),
            removedMembers = victims.map { it.name },
            removedOverrides = roster.overrides.size - keptOverrides.size,
            keptSelf = keptSelf?.name,
        )
    }

    // ------------------------------------------------------------ 班序

    fun upsertPattern(roster: Roster, pattern: CustomPattern): Roster {
        val exists = roster.patterns.any { it.id == pattern.id }
        val patterns = if (exists) roster.patterns.map { if (it.id == pattern.id) pattern else it } else roster.patterns + pattern
        return roster.copy(patterns = patterns, updatedAt = now())
    }

    fun patternUsage(roster: Roster, patternId: String): PatternUsage {
        val victims = roster.members.filter { it.patternId == patternId }
        val ids = victims.map { it.id }.toSet()
        return PatternUsage(victims.map { it.name }, roster.overrides.count { it.memberId in ids })
    }

    fun removePattern(roster: Roster, patternId: String): RemovePatternResult {
        if (Patterns.isBuiltinPatternId(patternId)) {
            return RemovePatternResult(roster, emptyList(), 0, "builtin")
        }
        if (RosterQueries.getSelf(roster)?.patternId == patternId) {
            return RemovePatternResult(roster, emptyList(), 0, "self")
        }
        val victims = roster.members.filter { it.patternId == patternId }
        val victimIds = victims.map { it.id }.toSet()
        val keptOverrides = roster.overrides.filter { it.memberId !in victimIds }
        return RemovePatternResult(
            roster = roster.copy(
                patterns = roster.patterns.filter { it.id != patternId },
                members = roster.members.filter { it.patternId != patternId },
                overrides = keptOverrides,
                updatedAt = now(),
            ),
            removedMembers = victims.map { it.name },
            removedOverrides = roster.overrides.size - keptOverrides.size,
            blocked = null,
        )
    }
}
