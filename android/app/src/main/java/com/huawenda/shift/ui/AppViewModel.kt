package com.huawenda.shift.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.huawenda.shift.ShiftApplication
import com.huawenda.shift.domain.model.Roster
import com.huawenda.shift.domain.model.SalaryInput
import com.huawenda.shift.domain.model.SalaryRules
import com.huawenda.shift.domain.model.SalaryRules.SelfIdentity
import com.huawenda.shift.domain.roster.RosterCommands
import com.huawenda.shift.domain.roster.SelfCommands
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 应用级 ViewModel：唯一与 RosterRepository 打交道的入口。
 * 页面只读 [roster]，写操作一律通过这里的纯函数事务提交。
 */
class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as ShiftApplication).repository

    private val _roster = MutableStateFlow(Roster())
    val roster: StateFlow<Roster> = _roster.asStateFlow()

    private val prefs = application.getSharedPreferences("shift_prefs", android.content.Context.MODE_PRIVATE)
    private val _themeMode = MutableStateFlow(prefs.getString("theme_mode", "system") ?: "system")
    /** "system" | "light" | "dark" */
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    fun setThemeMode(mode: String) {
        prefs.edit().putString("theme_mode", mode).apply()
        _themeMode.value = mode
    }

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    init {
        viewModelScope.launch {
            _roster.value = repository.load()
            _loaded.value = true
            repository.roster.collect { _roster.value = it }
        }
    }

    fun commit(transform: (Roster) -> Roster) {
        viewModelScope.launch { repository.update(transform) }
    }

    fun replaceRoster(roster: Roster) {
        viewModelScope.launch { repository.replaceAll(roster) }
    }

    /** 设置 / 修改本人身份（换人时清空本人记录与薪资由领域层保证） */
    fun applySelf(identity: SelfIdentity, onDone: (ApplyOutcome) -> Unit = {}) {
        viewModelScope.launch {
            val current = _roster.value
            val errors = SelfCommands.validateSelf(current, identity)
            if (errors.isNotEmpty()) { onDone(ApplyOutcome(errors = errors)); return@launch }
            val result = SelfCommands.applySelf(current, identity)
            repository.replaceAll(result.roster)
            onDone(ApplyOutcome(created = result.created, cleared = result.clearedOverrides))
        }
    }

    fun saveSalary(salary: SalaryInput) {
        commit { SelfCommands.saveSalary(it, salary) }
    }

    data class ColleagueInput(val name: String, val patternId: String, val position: String? = null)

    /** 向导一次提交：建本人 + 追加同事，整体落盘；返回错误文案列表（空 = 成功） */
    fun completeWizard(
        selfName: String,
        selfPatternId: String,
        selfPosition: String?,
        colleagues: List<ColleagueInput>,
        onDone: (List<String>) -> Unit,
    ) {
        viewModelScope.launch {
            val current = _roster.value
            val identity = SelfIdentity(selfName, selfPatternId, selfPosition)
            val errors = ArrayList(SelfCommands.validateSelf(current, identity))
            val selfResult = if (errors.isEmpty()) SelfCommands.applySelf(current, identity) else null
            if (selfResult != null) {
                var roster = selfResult.roster
                val taken = roster.members.map { it.name }.toMutableSet()
                for (person in colleagues) {
                    val name = person.name.trim()
                    if (name.isEmpty()) {
                        errors.add("同事姓名不能为空")
                        continue
                    }
                    if (name.length > 12) errors.add("「$name」太长了，姓名请控制在 12 个字以内")
                    if (!taken.add(name)) errors.add("「$name」出现了两次")
                    if (!com.huawenda.shift.domain.pattern.Patterns.resolvePatterns(roster.patterns).has(person.patternId)) {
                        errors.add("「$name」还没有选班序")
                    }
                    roster = roster.copy(
                        members = roster.members + com.huawenda.shift.domain.model.Member(
                            id = com.huawenda.shift.domain.model.RosterIds.createMemberId(),
                            name = name,
                            patternId = person.patternId,
                            position = person.position?.trim()?.ifEmpty { null },
                        ),
                        updatedAt = System.currentTimeMillis(),
                    )
                }
                if (errors.isEmpty()) {
                    repository.replaceAll(roster)
                }
            }
            onDone(errors)
        }
    }

    fun addMember(name: String, patternId: String, position: String?, groupId: String?): List<String> {
        val current = _roster.value
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return listOf("请填写姓名")
        if (trimmed.length > 12) return listOf("姓名请控制在 12 个字以内")
        if (current.members.size >= com.huawenda.shift.domain.model.MAX_MEMBERS) {
            return listOf("成员不能超过 ${com.huawenda.shift.domain.model.MAX_MEMBERS} 人")
        }
        if (current.members.any { it.name.trim().lowercase() == trimmed.lowercase() }) {
            return listOf("「$trimmed」已经存在")
        }
        val errors = com.huawenda.shift.domain.roster.RosterNormalizer.validateMembers(
            listOf(com.huawenda.shift.domain.roster.MemberDraft(null, trimmed, patternId)),
            current.patterns,
            com.huawenda.shift.domain.roster.ValidateOptions(
                selfId = current.profile?.memberId,
                selfName = com.huawenda.shift.domain.roster.RosterQueries.getSelf(current)?.name,
            ),
        )
        if (errors.isNotEmpty()) return errors
        val member = com.huawenda.shift.domain.model.Member(
            id = com.huawenda.shift.domain.model.RosterIds.createMemberId(),
            name = trimmed,
            patternId = patternId,
            position = position?.trim()?.ifEmpty { null },
            groupId = groupId,
        )
        // 追加后按分组块重排：新成员落在所属分组末尾，不破坏「同组连续」约定
        commit { cur ->
            cur.copy(
                members = com.huawenda.shift.domain.model.orderMembersByGroup(cur.members + member, cur.groups),
                updatedAt = System.currentTimeMillis(),
            )
        }
        return emptyList()
    }
}

data class ApplyOutcome(val errors: List<String> = emptyList(), val created: Boolean = false, val cleared: Int = 0)
