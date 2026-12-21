package com.huawenda.shift.domain.importer

import com.huawenda.shift.domain.model.*
import com.huawenda.shift.domain.pattern.Patterns

data class SheetPerson(val name: String, val pattern: String, val position: String, val group: String)

data class MemberPatternEntry(val id: String, val name: String)

data class MemberImportPreview(
    val members: List<Member>,
    val newGroups: List<MemberGroup>,
    val duplicates: Int,
    val unknownPatterns: Int,
    val overGroups: Int,
    val overLimit: Int,
    val blankRows: Int,
)

data class SheetReadResult(val people: List<SheetPerson>, val blankRows: Int)

object MemberImportRules {
    private val NAME_HEADERS = listOf("姓名", "名字", "成员", "人员", "name")
    private val PATTERN_HEADERS = listOf("班序", "班序编号", "排班", "pattern")
    private val POSITION_HEADERS = listOf("岗位", "职位", "position")
    private val GROUP_HEADERS = listOf("分组", "部门", "组别", "group")
    private val HEADER_JUNK = Regex("[:：\\s]")

    private fun normalizeHeader(value: String): String = value.replace(HEADER_JUNK, "").lowercase()
    private fun normalizeName(value: String): String = value.trim().lowercase()
    private fun cellText(value: String?): String = value?.trim() ?: ""

    /**
     * 表头不写死列序：前三行内找「姓名」列；找不到就当纯数据表按 姓名/班序/岗位 前三列。
     * 分组列必须有表头才认。
     */
    fun parseSheetRows(table: List<List<String>>): SheetReadResult {
        if (table.isEmpty()) return SheetReadResult(emptyList(), 0)
        var nameCol = 0
        var patternCol = 1
        var positionCol = 2
        var groupCol = -1
        var startRow = 0
        for (row in 0 until minOf(table.size, 3)) {
            val headers = table[row].map { normalizeHeader(it) }
            val found = headers.indexOfFirst { it in NAME_HEADERS }
            if (found < 0) continue
            nameCol = found
            patternCol = headers.indexOfFirst { it in PATTERN_HEADERS }
            positionCol = headers.indexOfFirst { it in POSITION_HEADERS }
            groupCol = headers.indexOfFirst { it in GROUP_HEADERS }
            startRow = row + 1
            break
        }
        val people = ArrayList<SheetPerson>()
        var blankRows = 0
        for (row in startRow until table.size) {
            val cells = table[row]
            val name = cellText(cells.getOrNull(nameCol))
            if (name.isEmpty()) {
                if (cells.any { cellText(it).isNotEmpty() }) blankRows += 1
                continue
            }
            people.add(
                SheetPerson(
                    name = name,
                    pattern = if (patternCol >= 0) cellText(cells.getOrNull(patternCol)) else "",
                    position = if (positionCol >= 0) cellText(cells.getOrNull(positionCol)) else "",
                    group = if (groupCol >= 0) cellText(cells.getOrNull(groupCol)) else "",
                )
            )
        }
        return SheetReadResult(people, blankRows)
    }

    fun mergeImportedMembers(
        people: List<SheetPerson>,
        existingNames: List<String>,
        patterns: List<MemberPatternEntry>,
        defaultPatternId: String,
        existingGroups: List<MemberGroup> = emptyList(),
        defaultGroupId: String? = null,
    ): MemberImportPreview {
        val taken = existingNames.map { normalizeName(it) }.toMutableSet()
        val byId = patterns.associate { it.id.lowercase() to it.id }
        val byLabel = patterns.associate { normalizeName(it.name) to it.id }
        val groupByName = existingGroups.associate { groupNameKey(it.name) to it.id }.toMutableMap()
        val knownGroupIds = existingGroups.map { it.id }.toSet()
        val fallbackGroupId = defaultGroupId?.takeIf { it in knownGroupIds }

        var used = existingNames.size
        var groupTotal = existingGroups.size
        var duplicates = 0
        var unknownPatterns = 0
        var overGroups = 0
        var overLimit = 0
        val members = ArrayList<Member>()
        val newGroups = ArrayList<MemberGroup>()

        for (person in people) {
            // 与界面输入上限一致：姓名 / 岗位最长 12 字，超长截断（截断后再参与查重）
            val name = person.name.trim().take(12)
            val key = normalizeName(name)
            if (key in taken) { duplicates += 1; continue }
            if (used >= MAX_MEMBERS) { overLimit += 1; continue }

            var patternId = defaultPatternId
            val patternText = person.pattern.trim()
            if (patternText.isNotEmpty()) {
                val resolved = byId[patternText.lowercase()] ?: byLabel[normalizeName(patternText)]
                if (resolved != null) patternId = resolved else unknownPatterns += 1
            }

            var groupId = fallbackGroupId
            val groupName = person.group.trim().take(MAX_GROUP_NAME_LENGTH)
            if (groupName.isNotEmpty()) {
                val matched = groupByName[groupNameKey(groupName)]
                if (matched != null) {
                    groupId = matched
                } else if (groupTotal < MAX_MEMBER_GROUPS) {
                    val created = MemberGroup(RosterIds.createGroupId(), groupName)
                    newGroups.add(created)
                    groupByName[groupNameKey(created.name)] = created.id
                    groupTotal += 1
                    groupId = created.id
                } else {
                    overGroups += 1
                }
            }

            val position = person.position.trim().take(12)
            members.add(
                Member(
                    id = RosterIds.createMemberId(),
                    name = name,
                    patternId = patternId,
                    position = position.ifEmpty { null },
                    groupId = groupId,
                )
            )
            taken.add(key)
            used += 1
        }
        return MemberImportPreview(members, newGroups, duplicates, unknownPatterns, overGroups, overLimit, 0)
    }

    /** 把预览里的成员与新分组并入花名册（按分组块重排）；没有可导入成员时原样返回 */
    fun applyImport(roster: Roster, preview: MemberImportPreview): Roster {
        if (preview.members.isEmpty()) return roster
        val mergedGroups = roster.groups + preview.newGroups.filter { ng -> roster.groups.none { it.id == ng.id } }
        return roster.copy(
            members = orderMembersByGroup(roster.members + preview.members, mergedGroups),
            groups = mergedGroups,
            updatedAt = System.currentTimeMillis(),
        )
    }

    fun describeImport(result: MemberImportPreview): String {
        val parts = ArrayList<String>()
        parts.add("已导入 ${result.members.size} 位成员")
        if (result.newGroups.isNotEmpty()) parts.add("新建 ${result.newGroups.size} 个分组")
        if (result.duplicates > 0) parts.add("跳过 ${result.duplicates} 位重名")
        if (result.unknownPatterns > 0) parts.add("${result.unknownPatterns} 位班序未识别，已用默认班序")
        if (result.overGroups > 0) parts.add("分组已达 $MAX_MEMBER_GROUPS 个上限，${result.overGroups} 位未归组")
        if (result.overLimit > 0) parts.add("超出 $MAX_MEMBERS 人上限，丢弃 ${result.overLimit} 位")
        if (result.blankRows > 0) parts.add("${result.blankRows} 行缺姓名已忽略")
        return parts.joinToString("，") + "。"
    }
}
