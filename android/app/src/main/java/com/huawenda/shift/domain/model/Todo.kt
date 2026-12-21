package com.huawenda.shift.domain.model

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import kotlin.random.Random

data class TodoGroup(val date: String, val todos: List<Todo>)

data class TodoSummary(val total: Int, val done: Int, val pending: Int)

object TodoRules {
    val TODO_TONES: List<Int> = listOf(1, 2, 3, 4, 5, 6)
    const val MAX_TODO_TEXT = 60
    private const val PREFIX = "t-"
    private val DATE_RE = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val KEY_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun isTodoTone(value: Any?): Boolean = value is Number && value.toInt() in TODO_TONES && value.toDouble() == value.toInt().toDouble()

    fun todoToneFromId(id: String): Int {
        var hash = 0L
        for (c in id) hash = (hash * 31 + c.code) and 0xFFFFFFFFL
        return TODO_TONES[(hash % TODO_TONES.size).toInt()]
    }

    fun pickTodoTone(previous: Int?, random: Random = Random.Default): Int {
        val candidates = if (previous != null) TODO_TONES.filter { it != previous } else TODO_TONES
        return candidates[random.nextInt(candidates.size)]
    }

    fun createTodoId(): String = "$PREFIX${java.lang.Long.toString(System.currentTimeMillis(), 36)}-${rand6()}"

    fun isDateKey(value: String): Boolean {
        if (!DATE_RE.matches(value)) return false
        return try {
            val date = LocalDate.parse(value, KEY_FMT)
            val parts = value.split("-")
            date.year == parts[0].toInt() && date.monthValue == parts[1].toInt() && date.dayOfMonth == parts[2].toInt()
        } catch (e: DateTimeParseException) {
            false
        }
    }

    /** raw 为 JSON 反序列化后的 Map/原始值；非法返回 null */
    fun normalizeTodo(raw: Any?): Todo? {
        val record = raw as? Map<*, *> ?: return null
        val id = (record["id"] as? String)?.trim().orEmpty()
        val date = (record["date"] as? String)?.trim().orEmpty()
        val text = (record["text"] as? String)?.trim().orEmpty()
        if (id.isEmpty() || !isDateKey(date) || text.isEmpty()) return null
        val toneRaw = record["tone"]
        val tone = if (isTodoTone(toneRaw)) (toneRaw as Number).toInt() else todoToneFromId(id)
        val done = record["done"] == true
        val createdRaw = record["createdAt"] as? Number
        return Todo(
            id = id,
            date = date,
            text = text.take(MAX_TODO_TEXT),
            tone = tone,
            done = done,
            createdAt = if (createdRaw != null && createdRaw.toDouble().isFinite()) createdRaw.toLong() else 0L,
        )
    }

    fun normalizeTodos(raw: List<Any?>?): List<Todo> {
        if (raw == null) return emptyList()
        val byId = LinkedHashMap<String, Todo>()
        for (item in raw) {
            val todo = normalizeTodo(item) ?: continue
            if (!byId.containsKey(todo.id)) byId[todo.id] = todo
        }
        return sortTodos(byId.values.toList())
    }

    fun sortTodos(todos: List<Todo>): List<Todo> =
        todos.sortedWith(compareBy<Todo>({ it.date }, { it.createdAt }, { it.id }))

    fun todosOfDate(todos: List<Todo>, date: String): List<Todo> = todos.filter { it.date == date }

    fun groupTodosByDate(todos: List<Todo>): List<TodoGroup> {
        val groups = LinkedHashMap<String, MutableList<Todo>>()
        sortTodos(todos).forEach { groups.getOrPut(it.date) { ArrayList() }.add(it) }
        return groups.entries.sortedBy { it.key }.map { TodoGroup(it.key, it.value) }
    }

    fun summarizeTodos(todos: List<Todo>): TodoSummary {
        val done = todos.count { it.done }
        return TodoSummary(todos.size, done, todos.size - done)
    }

    private fun rand6(): String {
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        return (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }
}

data class Todo(
    val id: String,
    val date: String,
    val text: String,
    val tone: Int,
    val done: Boolean = false,
    val createdAt: Long = 0L,
)
