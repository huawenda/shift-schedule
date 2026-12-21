package com.huawenda.shift.data.local

import com.huawenda.shift.domain.backup.BackupCodec
import com.huawenda.shift.domain.json.toPlain
import com.huawenda.shift.domain.model.Roster
import com.huawenda.shift.domain.roster.RosterNormalizer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 本地持久化格式：整份 Roster 以单键 JSON 保存（备份 roster 字段 + updatedAt）。
 * 读回时一律走 normalizeRosterDetailed，绝不抛异常。
 */
object LocalRosterCodec {
    private val compact = Json { encodeDefaults = true; explicitNulls = true }

    /** 解码结果；[corrupted] 表示原文无法解析（调用方应保留原文并提示用户） */
    data class Decoded(val roster: Roster, val corrupted: Boolean = false)

    fun encode(roster: Roster): String {
        val json: JsonObject = JsonObject(BackupCodec.rosterToJson(roster) + ("updatedAt" to JsonPrimitive(roster.updatedAt)))
        return compact.encodeToString(JsonObject.serializer(), json)
    }

    /**
     * 读回本地 JSON：空文本视为首次使用（空花名册、未损坏）；
     * 无法解析或根不是对象时标记 corrupted，仍返回空花名册而不抛异常。
     */
    fun decodeResult(text: String?): Decoded {
        if (text.isNullOrBlank()) return Decoded(Roster(), corrupted = false)
        return try {
            val el = Json.parseToJsonElement(text)
            if (el !is JsonObject) return Decoded(Roster(), corrupted = true)
            Decoded(RosterNormalizer.normalizeRoster(el.toPlain()), corrupted = false)
        } catch (e: Exception) {
            Decoded(Roster(), corrupted = true)
        }
    }

    fun decode(text: String?): Roster = decodeResult(text).roster
}

interface RosterStore {
    suspend fun read(): String?
    suspend fun write(text: String)

    /** 读到损坏数据时，把原始文本另存一份，便于事后恢复（默认不存） */
    suspend fun keepCorrupt(text: String) {}

    /** 之前保留的损坏数据原文（没有则为 null） */
    suspend fun readCorrupt(): String? = null
}
