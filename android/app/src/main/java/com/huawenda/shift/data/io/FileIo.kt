package com.huawenda.shift.data.io

import android.content.ContentResolver
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** SAF 文件读写（备份导入导出、成员表格读取共用）；只使用系统临时 URI 授权，不申请存储权限。 */
object FileIo {
    suspend fun readText(resolver: ContentResolver, uri: Uri): String = withContext(Dispatchers.IO) {
        try {
            resolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                ?: throw IOException("无法打开文件")
        } catch (e: IOException) {
            throw IOException("读取文件失败：${e.message ?: "未知错误"}")
        }
    }

    suspend fun readBytes(resolver: ContentResolver, uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        try {
            resolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IOException("无法打开文件")
        } catch (e: IOException) {
            throw IOException("读取文件失败：${e.message ?: "未知错误"}")
        }
    }

    suspend fun writeText(resolver: ContentResolver, uri: Uri, text: String) = withContext(Dispatchers.IO) {
        try {
            resolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                ?: throw IOException("无法写入文件")
        } catch (e: IOException) {
            throw IOException("保存文件失败：${e.message ?: "未知错误"}")
        }
    }

    /** 从 URI 取一个可读文件名（用于判断扩展名 / 错误提示） */
    fun displayName(resolver: ContentResolver, uri: Uri): String {
        try {
            resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return c.getString(idx) ?: ""
                }
            }
        } catch (_: Exception) { }
        return uri.lastPathSegment ?: ""
    }
}
