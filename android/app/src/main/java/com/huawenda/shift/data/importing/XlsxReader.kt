package com.huawenda.shift.data.importing

import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * 轻量 xlsx 首表读取：只解析 sharedStrings + 首张工作表。
 * 不引入 Apache POI（Android 上体积过大）；用 JDK/Android 都自带的 zip + DOM 解析。
 */
object XlsxReader {
    class XlsxFormatException(message: String) : Exception(message)

    fun readFirstSheet(bytes: ByteArray): List<List<String>> {
        val entries = unzip(bytes)
        val workbookPath = "xl/workbook.xml"
        val relsPath = "xl/_rels/workbook.xml.rels"
        val sheetPath = resolveFirstSheetPath(entries, workbookPath, relsPath)
            ?: entries.keys.firstOrNull { it.startsWith("xl/worksheets/") && it.endsWith(".xml") }
            ?: throw XlsxFormatException("Excel 文件里没有工作表")
        val shared = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val sheetBytes = entries[sheetPath] ?: throw XlsxFormatException("找不到工作表内容")
        return parseSheet(sheetBytes, shared)
    }

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val map = LinkedHashMap<String, ByteArray>()
        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val out = ByteArrayOutputStream()
                    zip.copyTo(out)
                    map[entry.name.removePrefix("/")] = out.toByteArray()
                }
            }
        } catch (e: Exception) {
            throw XlsxFormatException("无法读取 Excel 文件内容")
        }
        return map
    }

    private fun parseXml(bytes: ByteArray): Document {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = false
        try {
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        } catch (_: Exception) { }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

    private fun resolveFirstSheetPath(entries: Map<String, ByteArray>, workbookPath: String, relsPath: String): String? {
        val workbookBytes = entries[workbookPath] ?: return null
        val relsBytes = entries[relsPath] ?: return null
        return try {
            val wb = parseXml(workbookBytes)
            val sheet = wb.getElementsByTagName("sheet").let { if (it.length > 0) it.item(0) as Element else null } ?: return null
            var rid = sheet.getAttribute("r:id")
            if (rid.isNullOrEmpty()) {
                val attrs = sheet.attributes
                for (i in 0 until attrs.length) {
                    val a = attrs.item(i)
                    if (a.nodeName.endsWith(":id")) { rid = a.nodeValue; break }
                }
            }
            if (rid.isNullOrEmpty()) return null
            val rels = parseXml(relsBytes)
            val relNodes = rels.getElementsByTagName("Relationship")
            for (i in 0 until relNodes.length) {
                val rel = relNodes.item(i) as Element
                if (rel.getAttribute("Id") == rid) {
                    var target = rel.getAttribute("Target").replace('\\', '/')
                    if (target.startsWith("/")) return target.removePrefix("/")
                    if (target.startsWith("xl/")) return target
                    return "xl/$target"
                }
            }
            null
        } catch (e: Exception) {
            null
        }
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val doc = parseXml(bytes)
        val result = ArrayList<String>()
        val siNodes = doc.getElementsByTagName("si")
        for (i in 0 until siNodes.length) {
            val si = siNodes.item(i) as Element
            val tNodes = si.getElementsByTagName("t")
            val sb = StringBuilder()
            for (j in 0 until tNodes.length) sb.append(tNodes.item(j).textContent ?: "")
            result.add(sb.toString())
        }
        return result
    }

    private fun parseSheet(bytes: ByteArray, shared: List<String>): List<List<String>> {
        val doc = parseXml(bytes)
        val rowsOut = ArrayList<Pair<Int, List<String>>>()
        val rowNodes = doc.getElementsByTagName("row")
        for (i in 0 until rowNodes.length) {
            val rowEl = rowNodes.item(i) as Element
            val rowIndex = rowEl.getAttribute("r").toIntOrNull() ?: (i + 1)
            val cells = ArrayList<String>()
            var colSeq = 0
            val cellNodes = rowEl.getElementsByTagName("c")
            for (j in 0 until cellNodes.length) {
                val cell = cellNodes.item(j) as Element
                val ref = cell.getAttribute("r")
                val col = if (ref.isNotEmpty()) columnIndex(ref) else colSeq
                colSeq = col + 1
                while (cells.size <= col) cells.add("")
                cells[col] = cellValue(cell, shared)
            }
            rowsOut.add(rowIndex to cells)
        }
        return rowsOut.sortedBy { it.first }.map { it.second }.filter { row -> row.any { it.isNotBlank() } }
    }

    private fun cellValue(cell: Element, shared: List<String>): String {
        val type = cell.getAttribute("t")
        if (type == "inlineStr") {
            val tNodes = cell.getElementsByTagName("t")
            val sb = StringBuilder()
            for (i in 0 until tNodes.length) sb.append(tNodes.item(i).textContent ?: "")
            return sb.toString()
        }
        val v = cell.getElementsByTagName("v").let { if (it.length > 0) it.item(0).textContent ?: "" else "" }
        return when (type) {
            "s" -> v.toIntOrNull()?.let { shared.getOrNull(it) } ?: ""
            "str", "b", "e" -> v
            else -> if (v.isEmpty()) "" else formatNumber(v)
        }
    }

    private fun formatNumber(raw: String): String {
        val d = raw.toDoubleOrNull() ?: return raw
        if (d == Math.floor(d) && Math.abs(d) < 1e15) return d.toLong().toString()
        return DecimalFormat("0.##########", DecimalFormatSymbols(Locale.US)).format(d)
    }

    private fun columnIndex(ref: String): Int {
        var col = 0
        for (c in ref) {
            if (c in 'A'..'Z') col = col * 26 + (c - 'A' + 1)
            else if (c in 'a'..'z') col = col * 26 + (c - 'a' + 1)
            else break
        }
        return (col - 1).coerceAtLeast(0)
    }
}
