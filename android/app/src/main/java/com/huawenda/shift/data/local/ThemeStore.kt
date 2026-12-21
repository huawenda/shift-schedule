package com.huawenda.shift.data.local

import android.content.Context
import androidx.core.content.edit
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** 外观模式的持久化入口（便于 ViewModel 用内存实现做单测）。 */
interface ThemeStore {
    suspend fun read(): String?
    suspend fun write(mode: String)

    /** 旧版把主题存在 SharedPreferences("shift_prefs")：DataStore 没有值时迁移一次并清掉旧键 */
    suspend fun migrateLegacyIfNeeded(): String?
}

private val Context.themeDataStore by preferencesDataStore(name = "shift_settings")

/** DataStore 单键（`theme_mode`）实现。 */
class DataStoreThemeStore(private val context: Context) : ThemeStore {
    private val key = stringPreferencesKey("theme_mode")

    override suspend fun read(): String? = context.themeDataStore.data.map { it[key] }.first()

    override suspend fun write(mode: String) {
        context.themeDataStore.edit { it[key] = mode }
    }

    override suspend fun migrateLegacyIfNeeded(): String? {
        val current = read()
        if (current != null) return current
        val legacyPrefs = context.getSharedPreferences("shift_prefs", Context.MODE_PRIVATE)
        val legacy = legacyPrefs.getString("theme_mode", null) ?: return null
        write(legacy)
        legacyPrefs.edit { remove("theme_mode") }
        return legacy
    }
}
