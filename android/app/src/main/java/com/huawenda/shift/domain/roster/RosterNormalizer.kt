package com.huawenda.shift.domain.roster

import com.huawenda.shift.domain.model.*
import com.huawenda.shift.domain.pattern.CustomPattern
import com.huawenda.shift.domain.pattern.PATTERN_CYCLE_LENGTH
import com.huawenda.shift.domain.pattern.Patterns
import com.huawenda.shift.domain.rules.LeaveDuration
import com.huawenda.shift.domain.rules.LeaveRules
import com.huawenda.shift.domain.rules.OvertimeRules

data class MemberDraft(val id: String? = null, val name: String, val patternId: String)

data class ValidateOptions(val selfId: String? = null, val selfName: String? = null)

data class NormalizeResult(val roster: Roster, val droppedMembers: List<String>)

object RosterNormalizer {
    private val DATE_RE = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    /** 返回中文错误文案；空数组表示通过 */
    fun validateMembers(members: List<MemberDraft>, customs: List<CustomPattern> = emptyList(), options: ValidateOptions = ValidateOptions()): List<String> {
        val errors = ArrayList<String>()
        val lookup = Patterns.resolvePatterns(customs)
        val selfName = options.selfName?.trim().orEmpty()
        val selfKey = if (selfName.isEmpty()) null else memberNameKey(selfName)
        if (members.isEmpty()) errors.add("至少需要一位成员")
        if (members.size > MAX_MEMBERS) errors.add("成员不能超过 $MAX_MEMBERS 人")
        val seen = HashMap<String, Int>()
        members.forEachIndexed { index, member ->
            val name = member.name.trim()
            val key = memberNameKey(name)
            if (name.isEmpty()) {
                errors.add("第 ${index + 1} 行还没有填姓名")
                return@forEachIndexed
            }
            if (name.length > 12) errors.add("「$name」太长了，姓名请控制在 12 个字以内")
            if (!lookup.has(member.patternId)) errors.add("「$name」还没有选班序")
            val isSelfRow = options.selfId != null && member.id == options.selfId
            val isSelfName = selfKey != null && key == selfKey
            if (!isSelfRow && isSelfName) {
                errors.add("「$name」与本人同名，请换一个 —— 否则矩阵里分不清哪一行是你")
            }
            val previous = seen[key]
            if (previous != null && !isSelfName) {
                errors.add("「$name」出现了两次（第 ${previous + 1} 行和第 ${index + 1} 行）")
            } else if (previous == null) {
                seen[key] = index
            }
        }
        return errors
    }

    /** 组名校验；返回错误文案，null 表示通过 */
    fun validateGroupName(name: String, groups: List<MemberGroup>, editingId: String? = null): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "请填写组名"
        if (trimmed.length > MAX_GROUP_NAME_LENGTH) return "组名请控制在 $MAX_GROUP_NAME_LENGTH 个字以内"
        val duplicate = groups.find { it.id != editingId && groupNameKey(it.name) == groupNameKey(trimmed) }
        if (duplicate != null) return "已经有叫「${duplicate.name}」的分组了"
        if (editingId == null && groups.size >= MAX_MEMBER_GROUPS) return "分组最多 $MAX_MEMBER_GROUPS 个，删掉一个再加"
        return null
    }

    private fun normalizeGroups(raw: List<Any?>?): List<MemberGroup> {
        if (raw == null) return emptyList()
        val groups = ArrayList<MemberGroup>()
        val ids = HashSet<String>()
        val names = HashSet<String>()
        for (item in raw) {
            if (groups.size >= MAX_MEMBER_GROUPS) break
            val record = item as? Map<*, *> ?: continue
            val id = (record["id"] as? String)?.trim().orEmpty()
            val name = (record["name"] as? String)?.trim()?.take(MAX_GROUP_NAME_LENGTH).orEmpty()
            if (id.isEmpty() || name.isEmpty()) continue
            val key = groupNameKey(name)
            if (id in ids || key in names) continue
            ids.add(id); names.add(key)
            groups.add(MemberGroup(id, name))
        }
        return groups
    }

    private fun normalizeMember(raw: Any?, knownPatternIds: Set<String>, knownGroupIds: Set<String>): Member? {
        val record = raw as? Map<*, *> ?: return null
        val id = (record["id"] as? String)?.trim().orEmpty()
        val name = (record["name"] as? String)?.trim().orEmpty()
        val position = (record["position"] as? String)?.trim().orEmpty()
        val patternId = (record["patternId"] as? String)?.trim().orEmpty()
        val groupId = (record["groupId"] as? String)?.trim().orEmpty()
        if (id.isEmpty() || name.isEmpty() || patternId !in knownPatternIds) return null
        return Member(
            id = id,
            name = name,
            patternId = patternId,
            position = position.ifEmpty { null },
            groupId = groupId.takeIf { it.isNotEmpty() && it in knownGroupIds },
        )
    }

    private fun normalizeOverride(raw: Any?, memberIds: Set<String>): DayOverride? {
        val record = raw as? Map<*, *> ?: return null
        val memberId = (record["memberId"] as? String)?.trim().orEmpty()
        val date = (record["date"] as? String)?.trim().orEmpty()
        val shift = ShiftType.fromLabel(record["shift"] as? String)
        if (memberId.isEmpty() || memberId !in memberIds) return null
        if (!DATE_RE.matches(date)) return null
        if (shift == null) return null
        val hours = (record["overtimeHours"] as? Number)?.toDouble()
        val legal = if (record["isLegal"] == true) true else null
        val extra = OvertimeRules.sanitizeOvertime(shift, hours, legal)
        val leave = LeaveRules.sanitizeLeave(shift.label, record["leaveDuration"])
        return DayOverride(
            memberId = memberId,
            date = date,
            shift = shift,
            overtimeHours = extra.overtimeHours,
            isLegal = extra.isLegal,
            leaveDuration = if (leave == LeaveDuration.HALF) leave else null,
        )
    }

    fun normalizeRosterDetailed(value: Any?): NormalizeResult {
        val record = value as? Map<*, *> ?: return NormalizeResult(EMPTY_ROSTER.copy(), emptyList())
        val groups = normalizeGroups(record["groups"] as? List<*>)
        val knownGroupIds = groups.map { it.id }.toSet()

        val patterns = Patterns.normalizeCustomPatterns(record["patterns"] as? List<*>)
        val knownPatternIds = Patterns.BUILTIN_PATTERN_IDS.toSet() + patterns.map { it.id }

        val rawMembers = record["members"] as? List<*> ?: emptyList<Any?>()
        val members = ArrayList<Member>()
        val dropped = ArrayList<String>()
        val ids = HashSet<String>()
        val names = HashSet<String>()
        for (item in rawMembers) {
            val rawName = ((item as? Map<*, *>)?.get("name") as? String)?.trim().orEmpty()
            val member = normalizeMember(item, knownPatternIds, knownGroupIds)
            if (member == null) {
                if (rawName.isNotEmpty()) dropped.add(rawName)
                continue
            }
            val key = memberNameKey(member.name)
            if (member.id in ids || key in names) {
                dropped.add(member.name)
                continue
            }
            ids.add(member.id); names.add(key)
            members.add(member)
        }

        val rawOverrides = record["overrides"] as? List<*> ?: emptyList<Any?>()
        val byKey = LinkedHashMap<String, DayOverride>()
        for (item in rawOverrides) {
            val override = normalizeOverride(item, ids) ?: continue
            byKey[overrideKey(override.memberId, override.date)] = override
        }
        val sortedOverrides = byKey.values.sortedBy { overrideKey(it.memberId, it.date) }

        var profile: Profile? = null
        val rawProfile = record["profile"] as? Map<*, *>
        if (rawProfile != null) {
            val memberId = (rawProfile["memberId"] as? String)?.trim().orEmpty()
            if (memberId.isNotEmpty() && memberId in ids) {
                profile = Profile(memberId, SalaryRules.normalizeSalary(rawProfile["salary"] as? Map<*, *>))
            }
        }
        val updatedRaw = record["updatedAt"] as? Number
        val updatedAt = if (updatedRaw != null && updatedRaw.toDouble().isFinite()) updatedRaw.toLong() else 0L

        val roster = Roster(
            members = orderMembersByGroup(members, groups),
            groups = groups,
            patterns = patterns,
            overrides = sortedOverrides,
            todos = TodoRules.normalizeTodos(record["todos"] as? List<*>),
            profile = profile,
            updatedAt = updatedAt,
        )
        return NormalizeResult(roster, dropped)
    }

    fun normalizeRoster(value: Any?): Roster = normalizeRosterDetailed(value).roster
}
