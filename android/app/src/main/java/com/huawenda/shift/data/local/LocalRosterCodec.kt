package com.huawenda.shift.data.local

import com.huawenda.shift.domain.backup.BackupCodec
import com.huawenda.shift.domain.json.toPlain
import com.huawenda.shift.domain.model.Roster
import com.huawenda.shift.domain.roster.RosterNormalizer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 本地持久化格式：与 Web 端 localStorage 里整套 Roster 同构（备份 roster 字段 + updatedAt）。
 * 读回时一律走 normalizeRosterDetailed，绝不抛异常。
 */
object LocalRosterCodec {
    private val compact = Json { encodeDefaults = true; explicitNulls = true }

    fun encode(roster: Roster): String {
        val json: JsonObject = JsonObject(BackupCodec.rosterToJson(roster) + ("updatedAt" to JsonPrimitive(roster.updatedAt)))
        return compact.encodeToString(JsonObject.serializer(), json)
    }

    fun decode(text: String?): Roster {
        if (text.isNullOrBlank()) return Roster()
        return try {
            val el = Json.parseToJsonElement(text)
            RosterNormalizer.normalizeRoster(el.toPlain())
        } catch (e: Exception) {
            Roster()
        }
    }
}

interface RosterStore {
    suspend fun read(): String?
    suspend fun write(text: String)
}
