package com.huawenda.shift.data

import com.huawenda.shift.data.local.LocalRosterCodec
import com.huawenda.shift.data.local.RosterStore
import com.huawenda.shift.domain.model.Roster
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 写盘失败：调用方应提示用户「本次改动未保存」，内存态保持为上一次成功落盘的内容 */
class RosterWriteException(cause: Throwable) : Exception("保存到本机失败", cause)

/** 启动加载结果；[corrupted] 表示本地原文无法解析，原文已保留到存储的损坏备份键 */
data class LoadResult(val roster: Roster, val corrupted: Boolean = false)

/**
 * 花名册仓库：唯一写入点。内存持有 StateFlow<Roster>，每次变更先落盘再推状态（串行化）。
 * 启动时调用 load() 从存储读回并归一化。
 */
class RosterRepository(private val store: RosterStore) {
    private val _roster = MutableStateFlow(Roster())
    val roster: StateFlow<Roster> = _roster.asStateFlow()
    private val mutex = Mutex()

    suspend fun load(): LoadResult = mutex.withLock {
        val raw = try {
            store.read()
        } catch (e: Exception) {
            _roster.value = Roster()
            return@withLock LoadResult(Roster(), corrupted = true)
        }
        val decoded = LocalRosterCodec.decodeResult(raw)
        if (decoded.corrupted && raw != null) {
            // 保留原始文本，避免后续写入覆盖掉本可恢复的数据
            try { store.keepCorrupt(raw) } catch (_: Exception) {}
        }
        _roster.value = decoded.roster
        LoadResult(decoded.roster, decoded.corrupted)
    }

    /** 读当前内存态（load 之后有效） */
    fun current(): Roster = _roster.value

    /** 以纯函数事务更新；落盘成功后再更新内存态；写盘失败抛 [RosterWriteException] 且内存态不变 */
    suspend fun update(transform: (Roster) -> Roster): Roster = mutex.withLock {
        val next = transform(_roster.value)
        if (next === _roster.value) return@withLock next
        writeToStore(next)
        _roster.value = next
        next
    }

    /** 用导入的花名册整体替换（导入备份 / 向导结束等） */
    suspend fun replaceAll(roster: Roster): Roster = mutex.withLock {
        writeToStore(roster)
        _roster.value = roster
        roster
    }

    private suspend fun writeToStore(roster: Roster) {
        try {
            store.write(LocalRosterCodec.encode(roster))
        } catch (e: Exception) {
            throw RosterWriteException(e)
        }
    }
}
