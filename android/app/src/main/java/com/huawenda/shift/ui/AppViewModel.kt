package com.huawenda.shift.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.huawenda.shift.ShiftApplication
import com.huawenda.shift.data.RosterRepository
import com.huawenda.shift.data.RosterWriteException
import com.huawenda.shift.data.local.ThemeStore
import com.huawenda.shift.domain.model.Roster
import com.huawenda.shift.domain.model.SalaryInput
import com.huawenda.shift.domain.model.SalaryRules.SelfIdentity
import com.huawenda.shift.domain.roster.ColleagueDraft
import com.huawenda.shift.domain.roster.RosterCommands
import com.huawenda.shift.domain.roster.SelfCommands
import com.huawenda.shift.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 应用级 ViewModel：唯一与 RosterRepository 打交道的入口。
 * 页面只读 [roster]，写操作一律以纯函数事务提交；业务校验与规则在 domain 层。
 * 依赖通过构造函数注入，便于用内存仓库做纯 JVM 单测。
 */
class AppViewModel(
    private val repository: RosterRepository,
    private val themeStore: ThemeStore,
) : ViewModel() {

    private val _roster = MutableStateFlow(Roster())
    val roster: StateFlow<Roster> = _roster.asStateFlow()

    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)

    /** 外观模式：跟随系统 / 浅色 / 深色 */
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        viewModelScope.launch {
            runCatching { themeStore.write(mode.storageValue) }
        }
    }

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val _startupCorrupt = MutableStateFlow(false)

    /** 启动时本地数据无法解析（原文已另行保留），界面需提示用户 */
    val startupCorrupt: StateFlow<Boolean> = _startupCorrupt.asStateFlow()

    fun dismissStartupCorrupt() {
        _startupCorrupt.value = false
    }

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)

    /** 一次性全局提示（例如写盘失败），由界面层收集后展示 */
    val messages: SharedFlow<String> = _messages

    init {
        viewModelScope.launch {
            runCatching { themeStore.migrateLegacyIfNeeded() }.getOrNull()?.let {
                _themeMode.value = ThemeMode.fromStorage(it)
            }
        }
        viewModelScope.launch {
            val result = repository.load()
            _roster.value = result.roster
            _startupCorrupt.value = result.corrupted
            _loaded.value = true
            repository.roster.collect { _roster.value = it }
        }
    }

    /** 统一的写盘包装：写盘失败时内存态保持上一次成功落盘的内容，并发出提示，不让异常冒到主线程 */
    private fun launchWrite(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: RosterWriteException) {
                _messages.tryEmit(WRITE_FAILED_MESSAGE)
            }
        }
    }

    fun commit(transform: (Roster) -> Roster) {
        launchWrite { repository.update(transform) }
    }

    fun replaceRoster(roster: Roster) {
        launchWrite { repository.replaceAll(roster) }
    }

    /** 设置 / 修改本人身份（换人时清空本人记录与薪资由领域层保证） */
    fun applySelf(identity: SelfIdentity, onDone: (ApplyOutcome) -> Unit = {}) {
        viewModelScope.launch {
            val current = _roster.value
            val errors = SelfCommands.validateSelf(current, identity)
            if (errors.isNotEmpty()) { onDone(ApplyOutcome(errors = errors)); return@launch }
            val result = SelfCommands.applySelf(current, identity)
            try {
                repository.replaceAll(result.roster)
                onDone(ApplyOutcome(created = result.created, cleared = result.clearedOverrides))
            } catch (e: RosterWriteException) {
                _messages.tryEmit(WRITE_FAILED_MESSAGE)
            }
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
            val result = SelfCommands.completeWizard(
                roster = _roster.value,
                selfName = selfName,
                selfPatternId = selfPatternId,
                selfPosition = selfPosition,
                colleagues = colleagues.map { ColleagueDraft(it.name, it.patternId, it.position) },
            )
            if (!result.ok) { onDone(result.errors); return@launch }
            try {
                repository.replaceAll(result.roster)
                onDone(emptyList())
            } catch (e: RosterWriteException) {
                onDone(listOf(WRITE_FAILED_MESSAGE))
            }
        }
    }

    /** 返回错误文案；空表示已提交落盘 */
    fun addMember(name: String, patternId: String, position: String?, groupId: String?): List<String> {
        val result = RosterCommands.addMember(_roster.value, name, patternId, position, groupId)
        if (result.errors.isNotEmpty()) return result.errors
        // 落盘时基于仓库当前态重新执行，避免与上一笔未完成的写入交错
        commit { cur -> RosterCommands.addMember(cur, name, patternId, position, groupId).roster }
        return emptyList()
    }

    companion object {
        private const val WRITE_FAILED_MESSAGE = "保存失败：本次改动没有写入本机，请检查存储空间后重试，并尽快导出备份。"

        /** 默认工厂：从 ShiftApplication 取仓库与外观存储 */
        fun factory(app: ShiftApplication): ViewModelProvider.Factory = viewModelFactory {
            initializer { AppViewModel(app.repository, app.themeStore) }
        }
    }
}

data class ApplyOutcome(val errors: List<String> = emptyList(), val created: Boolean = false, val cleared: Int = 0)
