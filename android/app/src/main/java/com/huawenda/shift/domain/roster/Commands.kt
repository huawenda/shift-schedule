package com.huawenda.shift.domain.roster

import com.huawenda.shift.domain.model.*
import com.huawenda.shift.domain.pattern.CustomPattern
import com.huawenda.shift.domain.pattern.Patterns
import com.huawenda.shift.domain.rules.LeaveDuration
import com.huawenda.shift.domain.rules.LeaveRules
import com.huawenda.shift.domain.rules.OvertimeRules
import kotlin.random.Random

data class RemoveMemberResult(val roster: Roster, val removedOverrides: Int)

data class RemoveGroupResult(val roster: Roster, val ungroupedMembers: List<String>)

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

    // ------------------------------------------------------------ 分组

    fun upsertGroup(roster: Roster, group: MemberGroup): Roster {
        val exists = roster.groups.any { it.id == group.id }
        val groups = if (exists) roster.groups.map { if (it.id == group.id) group else it } else roster.groups + group
        return roster.copy(groups = groups, updatedAt = now())
    }

    fun removeGroup(roster: Roster, groupId: String): RemoveGroupResult {
        if (roster.groups.none { it.id == groupId }) return RemoveGroupResult(roster, emptyList())
        val ungrouped = roster.members.filter { it.groupId == groupId }.map { it.name }
        val members = roster.members.map { if (it.groupId == groupId) it.copy(groupId = null) else it }
        val groups = roster.groups.filter { it.id != groupId }
        return RemoveGroupResult(
            roster.copy(
                groups = groups,
                members = orderMembersByGroup(members, groups),
                updatedAt = now(),
            ),
            ungrouped,
        )
    }

    fun groupUsage(roster: Roster, groupId: String): List<String> =
        roster.members.filter { it.groupId == groupId }.map { it.name }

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
