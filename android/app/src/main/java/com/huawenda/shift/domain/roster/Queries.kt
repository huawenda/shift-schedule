package com.huawenda.shift.domain.roster

import com.huawenda.shift.domain.model.*
import com.huawenda.shift.domain.pattern.CustomPattern
import com.huawenda.shift.domain.pattern.PatternLookup
import com.huawenda.shift.domain.pattern.Patterns

object RosterQueries {
    private var cachedPatternsRef: List<CustomPattern>? = null
    private var cachedLookup: PatternLookup? = null

    private fun lookupOf(roster: Roster): PatternLookup {
        val lookup = cachedLookup
        if (lookup == null || cachedPatternsRef !== roster.patterns) {
            cachedPatternsRef = roster.patterns
            cachedLookup = Patterns.resolvePatterns(roster.patterns)
        }
        return cachedLookup!!
    }

    fun findMember(roster: Roster, memberId: String): Member? = roster.members.firstOrNull { it.id == memberId }

    fun getSelf(roster: Roster): Member? {
        val profile = roster.profile ?: return null
        return findMember(roster, profile.memberId)
    }

    fun isSelf(roster: Roster, memberId: String): Boolean = roster.profile?.memberId == memberId

    fun getOverrideMap(roster: Roster): Map<String, ShiftType> {
        val map = LinkedHashMap<String, ShiftType>()
        roster.overrides.forEach { map[overrideKey(it.memberId, it.date)] = it.shift }
        return map
    }

    fun getRecordMap(roster: Roster): Map<String, DayOverride> {
        val map = LinkedHashMap<String, DayOverride>()
        roster.overrides.forEach { map[overrideKey(it.memberId, it.date)] = it }
        return map
    }

    fun getDayRecord(roster: Roster, memberId: String, date: String): DayOverride? {
        val key = overrideKey(memberId, date)
        return roster.overrides.firstOrNull { overrideKey(it.memberId, it.date) == key }
    }

    fun getEffectiveShift(roster: Roster, member: Member, date: String, overrideMap: Map<String, ShiftType>): ShiftType? {
        val edited = overrideMap[overrideKey(member.id, date)]
        if (edited != null) return edited
        return getTemplateShift(roster, member, date)
    }

    fun getTemplateShift(roster: Roster, member: Member, date: String): ShiftType? =
        lookupOf(roster).getShift(member.patternId, date)

    fun patternLabelOf(roster: Roster, member: Member): String = lookupOf(roster).labelOf(member.patternId)

    fun patternNameOf(roster: Roster, patternId: String): String = lookupOf(roster).labelOf(patternId)

    fun findGroup(roster: Roster, groupId: String?): MemberGroup? {
        if (groupId.isNullOrEmpty()) return null
        return roster.groups.firstOrNull { it.id == groupId }
    }

    fun groupNameOf(roster: Roster, groupId: String?): String = findGroup(roster, groupId)?.name ?: ""

    /** groupId 为 null 表示全部 */
    fun membersOfGroup(roster: Roster, groupId: String?): List<Member> =
        if (groupId == null) roster.members else roster.members.filter { it.groupId == groupId }
}
