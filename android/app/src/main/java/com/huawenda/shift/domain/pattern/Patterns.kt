package com.huawenda.shift.domain.pattern

import com.huawenda.shift.domain.date.DateUtils
import com.huawenda.shift.domain.model.ShiftType
import kotlin.random.Random

const val PATTERN_CYCLE_LENGTH = 24
const val PATTERN_ANCHOR_DATE = "2026-06-07"
const val MAX_CUSTOM_PATTERNS = 10

data class ShiftPattern(val id: String, val shifts: List<ShiftType>)

data class CustomPattern(val id: String, val name: String, val shifts: List<ShiftType>)

data class CustomPatternDraft(val id: String? = null, val name: String, val shifts: List<ShiftType>)

object Patterns {
    private val D = ShiftType.DAY
    private val N = ShiftType.NIGHT
    private val R = ShiftType.REST

    private val RAW_BUILTIN: List<Pair<String, List<ShiftType>>> = listOf(
        "4A" to listOf(R, N, N, N, N, R, R, D, D, D, D, R, R, D, D, D, D, R, R, N, N, N, N, R),
        "4C" to listOf(N, R, R, N, N, N, N, R, R, D, D, D, D, R, R, D, D, D, D, R, R, N, N, N),
        "4D" to listOf(N, N, R, R, N, N, N, N, R, R, D, D, D, D, R, R, D, D, D, D, R, R, N, N),
        "4E" to listOf(N, N, N, R, R, N, N, N, N, R, R, D, D, D, D, R, R, D, D, D, D, R, R, N),
        "4F" to listOf(N, N, N, N, R, R, N, N, N, N, R, R, D, D, D, D, R, R, D, D, D, D, R, R),
        "4G" to listOf(R, N, N, N, N, R, R, N, N, N, N, R, R, D, D, D, D, R, R, D, D, D, D, R),
        "4H" to listOf(R, R, N, N, N, N, R, R, N, N, N, N, R, R, D, D, D, D, R, R, D, D, D, D),
        "4I" to listOf(D, R, R, N, N, N, N, R, R, N, N, N, N, R, R, D, D, D, D, R, R, D, D, D),
        "4J" to listOf(D, D, R, R, N, N, N, N, R, R, N, N, N, N, R, R, D, D, D, D, R, R, D, D),
        "4K" to listOf(D, D, D, R, R, N, N, N, N, R, R, N, N, N, N, R, R, D, D, D, D, R, R, D),
        "4M" to listOf(R, D, D, D, D, R, R, N, N, N, N, R, R, N, N, N, N, R, R, D, D, D, D, R),
        "4O" to listOf(D, R, R, D, D, D, D, R, R, N, N, N, N, R, R, N, N, N, N, R, R, D, D, D),
        "4Q" to listOf(D, D, D, R, R, D, D, D, D, R, R, N, N, N, N, R, R, N, N, N, N, R, R, D),
        "4R" to listOf(D, D, D, D, R, R, D, D, D, D, R, R, N, N, N, N, R, R, N, N, N, N, R, R),
        "4S" to listOf(R, D, D, D, D, R, R, D, D, D, D, R, R, N, N, N, N, R, R, N, N, N, N, R),
        "4T" to listOf(R, R, D, D, D, D, R, R, D, D, D, D, R, R, N, N, N, N, R, R, N, N, N, N),
        "4U" to listOf(N, R, R, D, D, D, D, R, R, D, D, D, D, R, R, N, N, N, N, R, R, N, N, N),
        "4V" to listOf(N, N, R, R, D, D, D, D, R, R, D, D, D, D, R, R, N, N, N, N, R, R, N, N),
        "4W" to listOf(N, N, N, R, R, D, D, D, D, R, R, D, D, D, D, R, R, N, N, N, N, R, R, N),
        "4X" to listOf(N, N, N, N, R, R, D, D, D, D, R, R, D, D, D, D, R, R, N, N, N, N, R, R),
    )

    val BUILTIN_PATTERNS: List<ShiftPattern> = RAW_BUILTIN.map { ShiftPattern(it.first, it.second) }
    val BUILTIN_PATTERN_IDS: List<String> = RAW_BUILTIN.map { it.first }
    private val builtinIdSet: Set<String> = BUILTIN_PATTERN_IDS.toSet()
    val PATTERN_SHIFT_OPTIONS: List<ShiftType> = listOf(ShiftType.DAY, ShiftType.NIGHT, ShiftType.REST)

    fun isBuiltinPatternId(value: String?): Boolean = value != null && value in builtinIdSet

    fun createCustomPatternId(): String = "cp-${ts36()}-${rand6()}"

    fun createBlankCustomPattern(): CustomPattern =
        CustomPattern(createCustomPatternId(), "", List(PATTERN_CYCLE_LENGTH) { ShiftType.REST })

    fun isValidPatternShifts(shifts: List<ShiftType>?): Boolean =
        shifts != null && shifts.size == PATTERN_CYCLE_LENGTH

    fun normalizeCustomPatterns(raw: List<Any?>?): List<CustomPattern> {
        if (raw == null) return emptyList()
        val result = ArrayList<CustomPattern>()
        val ids = HashSet<String>()
        val names = HashSet<String>()
        for (item in raw) {
            if (result.size >= MAX_CUSTOM_PATTERNS) break
            val record = item as? Map<*, *> ?: continue
            val id = (record["id"] as? String)?.trim().orEmpty()
            val name = (record["name"] as? String)?.trim().orEmpty()
            if (id.isEmpty() || name.isEmpty()) continue
            if (id in builtinIdSet || name in builtinIdSet) continue
            if (id in ids || name in names) continue
            val shifts = parseShiftList(record["shifts"]) ?: continue
            ids.add(id); names.add(name)
            result.add(CustomPattern(id, name, shifts))
        }
        return result
    }

    private fun parseShiftList(value: Any?): List<ShiftType>? {
        val list = value as? List<*> ?: return null
        if (list.size != PATTERN_CYCLE_LENGTH) return null
        val out = ArrayList<ShiftType>(list.size)
        for (v in list) {
            val s = ShiftType.fromLabel(v as? String) ?: return null
            out.add(s)
        }
        return out
    }

    /** 校验草稿；返回中文错误文案，空数组表示通过 */
    fun validateCustomPattern(draft: CustomPatternDraft, existing: List<CustomPattern>): List<String> {
        val errors = ArrayList<String>()
        val name = draft.name.trim()
        val isNew = draft.id == null
        if (name.isEmpty()) {
            errors.add("班序需要起个名字")
        } else if (name in builtinIdSet) {
            errors.add("「$name」是内置班序的代号，换一个名字")
        } else if (existing.any { it.id != draft.id && it.name == name }) {
            errors.add("已经有一条叫「$name」的班序了")
        }
        if (!isValidPatternShifts(draft.shifts)) errors.add("班序必须是完整的 $PATTERN_CYCLE_LENGTH 天")
        if (isNew && existing.size >= MAX_CUSTOM_PATTERNS) {
            errors.add("自定义班序最多 $MAX_CUSTOM_PATTERNS 条，删掉一条再加")
        }
        return errors
    }

    fun resolvePatterns(customs: List<CustomPattern> = emptyList()): PatternLookup {
        val byId = LinkedHashMap<String, ShiftPattern>()
        val labelById = HashMap<String, String>()
        BUILTIN_PATTERNS.forEach { byId[it.id] = it; labelById[it.id] = it.id }
        customs.forEach { byId[it.id] = ShiftPattern(it.id, it.shifts); labelById[it.id] = it.name }
        return PatternLookup(byId, labelById, customs)
    }

    fun getPatternShift(patternId: String, dateKey: String): ShiftType? =
        resolvePatterns().getShift(patternId, dateKey)

    fun getPatternPreview(patternId: String, dateKeys: List<String>): List<ShiftType> =
        dateKeys.mapNotNull { resolvePatterns().getShift(patternId, it) }

    private fun ts36(): String = java.lang.Long.toString(System.currentTimeMillis(), 36)
    private fun rand6(): String {
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        return (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }
}

class PatternLookup(
    private val byId: Map<String, ShiftPattern>,
    private val labelById: Map<String, String>,
    val custom: List<CustomPattern>,
) {
    val builtin: List<ShiftPattern> = Patterns.BUILTIN_PATTERNS
    val all: List<ShiftPattern> = Patterns.BUILTIN_PATTERNS + custom.map { ShiftPattern(it.id, it.shifts) }

    fun has(id: String): Boolean = byId.containsKey(id)
    fun get(id: String): ShiftPattern? = byId[id]
    fun getShift(id: String, dateKey: String): ShiftType? {
        val pattern = byId[id] ?: return null
        val offset = DateUtils.daysBetween(PATTERN_ANCHOR_DATE, dateKey)
        return pattern.shifts[DateUtils.positiveModulo(offset, PATTERN_CYCLE_LENGTH)]
    }

    fun labelOf(id: String): String = labelById[id] ?: id
}
