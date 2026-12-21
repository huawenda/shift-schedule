package com.huawenda.shift.data.importing

/** RFC4180 风格 CSV：支持引号、引号内逗号/换行、"" 转义、BOM、CRLF */
object CsvParser {
    fun parse(text: String): List<List<String>> {
        val input = text.removePrefix("\uFEFF")
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < input.length) {
            val c = input[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < input.length && input[i + 1] == '"') {
                        cell.append('"'); i += 2; continue
                    }
                    inQuotes = false; i++; continue
                }
                cell.append(c); i++; continue
            }
            when (c) {
                '"' -> { inQuotes = true; i++ }
                ',' -> { row.add(cell.toString()); cell.setLength(0); i++ }
                '\r' -> {
                    if (i + 1 < input.length && input[i + 1] == '\n') i++
                    row.add(cell.toString()); cell.setLength(0)
                    rows.add(row); row = ArrayList(); i++
                }
                '\n' -> {
                    row.add(cell.toString()); cell.setLength(0)
                    rows.add(row); row = ArrayList(); i++
                }
                else -> { cell.append(c); i++ }
            }
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) {
            row.add(cell.toString()); rows.add(row)
        }
        return rows
    }
}
