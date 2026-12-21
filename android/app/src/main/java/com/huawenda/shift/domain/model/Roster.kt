package com.huawenda.shift.domain.model

import com.huawenda.shift.domain.pattern.CustomPattern
import com.huawenda.shift.domain.rules.LeaveDuration
import kotlin.random.Random

data class MemberGroup(val id: String, val name: String)

data class Member(
    val id: String,
    val name: String,
    val patternId: String,
    val position: String? = null,
    val groupId: String? = null,
)

data class DayOverride(
    val memberId: String,
    val date: String,
    val shift: ShiftType,
    val overtimeHours: Double? = null,
    val isLegal: Boolean? = null,
    val leaveDuration: LeaveDuration? = null,
)

data class DayRecordInput(
    val shift: ShiftType,
    val overtimeHours: Double? = null,
    val isLegal: Boolean? = null,
    val leaveDuration: LeaveDuration? = null,
)

data class Profile(val memberId: String, val salary: SalaryInput)

data class Roster(
    val members: List<Member> = emptyList(),
    val groups: List<MemberGroup> = emptyList(),
    val overrides: List<DayOverride> = emptyList(),
    val patterns: List<CustomPattern> = emptyList(),
    val todos: List<Todo> = emptyList(),
    val profile: Profile? = null,
    val updatedAt: Long = 0L,
)

const val MAX_MEMBERS = 200
const val MAX_MEMBER_GROUPS = 20
const val MAX_GROUP_NAME_LENGTH = 12

val EMPTY_ROSTER = Roster()

fun overrideKey(memberId: String, date: String): String = "$memberId|$date"

object RosterIds {
    private fun rand6(random: Random): String {
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        return (1..6).map { chars[random.nextInt(chars.length)] }.joinToString("")
    }

    fun createMemberId(): String = "m-${java.lang.Long.toString(System.currentTimeMillis(), 36)}-${rand6(Random.Default)}"
    fun createGroupId(): String = "g-${java.lang.Long.toString(System.currentTimeMillis(), 36)}-${rand6(Random.Default)}"
}

fun groupNameKey(name: String): String = name.trim().lowercase()

/** 成员重名判定：去首尾空白、忽略大小写（界面新增、编辑、导入、本人校验共用） */
fun memberNameKey(name: String): String = name.trim().lowercase()

/** 按分组块排序：分组顺序 -> 组内原顺序 -> 未分组（含悬空 groupId）最后 */
fun <T> orderByGroup(items: List<T>, groups: List<MemberGroup>, groupIdOf: (T) -> String?): List<T> {
    val rank = groups.withIndex().associate { it.value.id to it.index }
    val buckets = LinkedHashMap<Int, MutableList<T>>()
    items.forEach { item ->
        val gid = groupIdOf(item)
        val index = if (gid != null && rank.containsKey(gid)) rank.getValue(gid) else groups.size
        buckets.getOrPut(index) { ArrayList() }.add(item)
    }
    val ordered = ArrayList<T>(items.size)
    for (index in 0..groups.size) buckets[index]?.let { ordered.addAll(it) }
    return ordered
}

fun orderMembersByGroup(members: List<Member>, groups: List<MemberGroup>): List<Member> =
    orderByGroup(members, groups) { it.groupId }
