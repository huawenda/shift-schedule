package com.huawenda.shift.domain.roster

import com.huawenda.shift.domain.model.*
import com.huawenda.shift.domain.model.SalaryRules.SelfIdentity
import com.huawenda.shift.domain.pattern.Patterns

data class SelfImpact(
    val changed: Boolean,
    val overrides: Int,
    val overtime: Int,
    val legal: Int,
    val salaryFilled: Int,
)

data class ApplySelfResult(
    val roster: Roster,
    val created: Boolean,
    val clearedOverrides: Int,
)

object SelfCommands {
    private fun now(): Long = System.currentTimeMillis()

    fun selfImpact(roster: Roster, input: SelfIdentity): SelfImpact {
        val self = RosterQueries.getSelf(roster)
            ?: return SelfImpact(false, 0, 0, 0, 0)
        val changed = self.name != input.name.trim() || self.patternId != input.patternId
        val own = roster.overrides.filter { it.memberId == self.id }
        return SelfImpact(
            changed = changed,
            overrides = own.size,
            overtime = own.count { (it.overtimeHours ?: 0.0) > 0 },
            legal = own.count { it.isLegal == true },
            salaryFilled = roster.profile?.let { SalaryRules.salaryFilledCount(it.salary) } ?: 0,
        )
    }

    fun validateSelf(roster: Roster, input: SelfIdentity): List<String> {
        val errors = ArrayList<String>()
        val name = input.name.trim()
        val self = RosterQueries.getSelf(roster)
        if (name.isEmpty()) errors.add("请填本人姓名")
        else if (name.length > 12) errors.add("姓名请控制在 12 个字以内")
        if (!Patterns.resolvePatterns(roster.patterns).has(input.patternId)) errors.add("请选择本人的班序")
        if (name.isNotEmpty()) {
            val clash = roster.members.any { it.name == name && it.id != self?.id }
            if (clash) errors.add("「$name」已经是一位同事了，本人姓名不能和同事重名")
        }
        if ((input.position ?: "").trim().length > 12) errors.add("岗位请控制在 12 个字以内")
        return errors
    }

    fun applySelf(roster: Roster, input: SelfIdentity): ApplySelfResult {
        val name = input.name.trim()
        val patternId = input.patternId
        val position = (input.position ?: "").trim()
        val self = RosterQueries.getSelf(roster)
        if (self == null) {
            val member = Member(
                id = RosterIds.createMemberId(),
                name = name,
                patternId = patternId,
                position = position.ifEmpty { null },
            )
            return ApplySelfResult(
                roster.copy(
                    members = roster.members + member,
                    profile = Profile(member.id, EMPTY_SALARY),
                    updatedAt = now(),
                ),
                created = true,
                clearedOverrides = 0,
            )
        }
        if (self.name == name && self.patternId == patternId) {
            if ((self.position ?: "") == position) return ApplySelfResult(roster, false, 0)
            return ApplySelfResult(
                roster.copy(
                    members = roster.members.map {
                        if (it.id == self.id) it.copy(position = position.ifEmpty { null }) else it
                    },
                    updatedAt = now(),
                ),
                created = false,
                clearedOverrides = 0,
            )
        }
        val keptOverrides = roster.overrides.filter { it.memberId != self.id }
        return ApplySelfResult(
            roster.copy(
                members = roster.members.map {
                    if (it.id == self.id) it.copy(name = name, patternId = patternId, position = position.ifEmpty { null }) else it
                },
                overrides = keptOverrides,
                profile = Profile(self.id, EMPTY_SALARY),
                updatedAt = now(),
            ),
            created = false,
            clearedOverrides = roster.overrides.size - keptOverrides.size,
        )
    }

    fun saveSalary(roster: Roster, salary: SalaryInput): Roster {
        val profile = roster.profile ?: return roster
        return roster.copy(
            profile = profile.copy(salary = SalaryRules.normalizeSalary(salary.asMap())),
            updatedAt = now(),
        )
    }

    private fun SalaryInput.asMap(): Map<String, Any?> = mapOf(
        "baseSalary" to baseSalary,
        "performanceAllowance" to performanceAllowance,
        "positionAllowance" to positionAllowance,
        "socialFund" to socialFund,
    )
}
