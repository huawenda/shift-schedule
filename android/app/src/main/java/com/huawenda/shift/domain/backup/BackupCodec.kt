package com.huawenda.shift.domain.backup

import com.huawenda.shift.domain.json.toPlain
import com.huawenda.shift.domain.model.*
import com.huawenda.shift.domain.roster.RosterNormalizer
import com.huawenda.shift.domain.rules.LeaveDuration
import kotlinx.serialization.json.*

const val BACKUP_APP_ID = "shift-schedule-local"
const val BACKUP_VERSION = 5

class BackupParseException(message: String) : Exception(message)

data class ImportResult(
    val roster: Roster,
    val memberCount: Int,
    val overrideCount: Int,
    val todoCount: Int,
    val droppedMembers: List<String>,
)

object BackupCodec {
    private val pretty = Json { prettyPrint = true; prettyPrintIndent = "  " }

    fun createBackupJson(roster: Roster, exportedAt: String): JsonObject = buildJsonObject {
        put("app", BACKUP_APP_ID)
        put("version", BACKUP_VERSION)
        put("exportedAt", exportedAt)
        put("roster", rosterToJson(roster))
    }

    /** 花名册本身（不含 updatedAt），备份与本地存储共用 */
    fun rosterToJson(roster: Roster): JsonObject = buildJsonObject {
            put("members", buildJsonArray { roster.members.forEach { add(memberJson(it)) } })
            put("groups", buildJsonArray { roster.groups.forEach {
                add(buildJsonObject { put("id", it.id); put("name", it.name) })
            } })
            put("overrides", buildJsonArray { roster.overrides.forEach { add(overrideJson(it)) } })
            put("patterns", buildJsonArray { roster.patterns.forEach {
                add(buildJsonObject {
                    put("id", it.id)
                    put("name", it.name)
                    put("shifts", buildJsonArray { it.shifts.forEach { s -> add(JsonPrimitive(s.label)) } })
                })
            } })
            put("todos", buildJsonArray { roster.todos.forEach {
                add(buildJsonObject {
                    put("id", it.id)
                    put("date", it.date)
                    put("text", it.text)
                    put("tone", it.tone)
                    put("done", it.done)
                    put("createdAt", it.createdAt)
                })
            } })
            val profile = roster.profile
            if (profile == null) put("profile", JsonNull)
            else put("profile", buildJsonObject {
                put("memberId", profile.memberId)
                put("salary", buildJsonObject {
                    put("baseSalary", profile.salary.baseSalary)
                    put("performanceAllowance", profile.salary.performanceAllowance)
                    put("positionAllowance", profile.salary.positionAllowance)
                    put("socialFund", profile.salary.socialFund)
                })
            })
    }

    private fun memberJson(m: Member): JsonObject = buildJsonObject {
        put("id", m.id)
        put("name", m.name)
        if (m.position != null) put("position", m.position)
        put("patternId", m.patternId)
        if (m.groupId != null) put("groupId", m.groupId)
    }

    private fun overrideJson(o: DayOverride): JsonObject = buildJsonObject {
        put("memberId", o.memberId)
        put("date", o.date)
        put("shift", o.shift.label)
        if (o.overtimeHours != null) put("overtimeHours", o.overtimeHours)
        if (o.isLegal == true) put("isLegal", true)
        if (o.leaveDuration == LeaveDuration.HALF) put("leaveDuration", o.leaveDuration.value)
    }

    /** 备份文本：与 Web 端 backupText 同构（2 空格缩进） */
    fun backupText(roster: Roster, exportedAt: String = nowIso()): String =
        pretty.encodeToString(JsonObject.serializer(), createBackupJson(roster, exportedAt))

    /** 解析备份文本；格式不对抛 BackupParseException（message 可直接展示） */
    fun parseBackup(text: String): ImportResult {
        val parsed: JsonElement = try {
            Json.parseToJsonElement(text)
        } catch (e: Exception) {
            throw BackupParseException("备份文件不是合法的 JSON")
        }
        if (parsed is JsonArray) {
            throw BackupParseException("这是旧版本的备份文件，当前版本不再支持导入，请用当前版本重新导出")
        }
        if (parsed !is JsonObject) {
            throw BackupParseException("备份文件格式无法识别")
        }
        val app = parsed["app"]
        if (app is JsonPrimitive && app.isString && app.content != BACKUP_APP_ID) {
            throw BackupParseException("这个备份文件不是「昼夜」导出的")
        }
        if (parsed.containsKey("dayRecords")) {
            throw BackupParseException("这是旧版本的备份文件，当前版本不再支持导入，请用当前版本重新导出")
        }
        val versionEl = parsed["version"]
        val versionNum = (versionEl as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull
        if (versionNum != BACKUP_VERSION.toDouble()) {
            val found = if (versionNum != null && versionNum == Math.floor(versionNum)) "v${versionNum.toInt()}" else "（没有版本号）"
            throw BackupParseException("备份文件是 $found，当前版本只认 v$BACKUP_VERSION，请用当前版本重新导出")
        }
        val rosterEl = parsed["roster"]
        if (rosterEl == null || rosterEl is JsonNull) {
            throw BackupParseException("备份文件里没有可恢复的数据")
        }
        val result = RosterNormalizer.normalizeRosterDetailed(rosterEl.toPlain())
        val roster = result.roster
        if (roster.members.isEmpty()) throw BackupParseException("备份文件里没有成员")
        return ImportResult(roster, roster.members.size, roster.overrides.size, roster.todos.size, result.droppedMembers)
    }

    fun buildBackupFileName(date: java.time.LocalDateTime): String {
        fun pad(v: Int) = v.toString().padStart(2, '0')
        val stamp = "${date.year}${pad(date.monthValue)}${pad(date.dayOfMonth)}-${pad(date.hour)}${pad(date.minute)}"
        return "昼夜-备份-$stamp.json"
    }

    private fun nowIso(): String = java.time.Instant.now().toString()
}
