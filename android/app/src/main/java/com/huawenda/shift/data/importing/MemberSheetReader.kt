package com.huawenda.shift.data.importing

import com.huawenda.shift.domain.importer.MemberImportRules
import com.huawenda.shift.domain.importer.SheetReadResult

class MemberSheetException(message: String) : Exception(message)

object MemberSheetReader {
    /** 按文件名与内容把 xlsx / csv 读成表格再走领域规则解析出人员行 */
    fun read(fileName: String, bytes: ByteArray): SheetReadResult {
        val name = fileName.lowercase()
        val table: List<List<String>> = when {
            name.endsWith(".xlsx") || name.endsWith(".xlsm") -> XlsxReader.readFirstSheet(bytes)
            name.endsWith(".csv") || name.endsWith(".txt") -> CsvParser.parse(String(bytes, Charsets.UTF_8))
            name.endsWith(".xls") -> throw MemberSheetException("暂不支持旧版 .xls，请在 Excel 里另存为 .xlsx 或 .csv 后再导入")
            else -> {
                // 没有扩展名时按内容嗅探：xlsx 是 zip 头 PK
                if (bytes.size > 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
                    XlsxReader.readFirstSheet(bytes)
                } else {
                    CsvParser.parse(String(bytes, Charsets.UTF_8))
                }
            }
        }
        return MemberImportRules.parseSheetRows(table)
    }
}
