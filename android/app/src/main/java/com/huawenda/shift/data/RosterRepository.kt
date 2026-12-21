package com.huawenda.shift.data

import com.huawenda.shift.data.local.LocalRosterCodec
import com.huawenda.shift.data.local.RosterStore
import com.huawenda.shift.domain.model.Roster
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 花名册仓库：唯一写入点。内存持有 StateFlow<Roster>，每次变更先落盘再推状态（串行化）。
 * 启动时调用 load() 从存储读回并归一化。
 */
class RosterRepository(private val store: RosterStore) {
    private val _roster = MutableStateFlow(Roster())
    val roster: StateFlow<Roster> = _roster.asStateFlow()
    private val mutex = Mutex()

    suspend fun load(): Roster = mutex.withLock {
        val loaded = LocalRosterCodec.decode(store.read())
        _roster.value = loaded
        loaded
    }

    /** 读当前内存态（load 之后有效） */
    fun current(): Roster = _roster.value

    /** 以纯函数事务更新；落盘成功后再更新内存态 */
    suspend fun update(transform: (Roster) -> Roster): Roster = mutex.withLock {
        val next = transform(_roster.value)
        if (next === _roster.value) return@withLock next
        store.write(LocalRosterCodec.encode(next))
        _roster.value = next
        next
    }

    /** 用导入的花名册整体替换（导入备份 / 向导结束等） */
    suspend fun replaceAll(roster: Roster): Roster = mutex.withLock {
        store.write(LocalRosterCodec.encode(roster))
        _roster.value = roster
        roster
    }
}
