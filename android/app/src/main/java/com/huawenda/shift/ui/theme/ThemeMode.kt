package com.huawenda.shift.ui.theme

/** 外观模式：跟随系统 / 浅色 / 深色（[storageValue] 为持久化用的稳定键名）。 */
enum class ThemeMode(val storageValue: String, val label: String) {
    SYSTEM("system", "跟随系统"),
    LIGHT("light", "浅色"),
    DARK("dark", "深色");

    companion object {
        fun fromStorage(value: String?): ThemeMode =
            entries.firstOrNull { it.storageValue == value } ?: SYSTEM
    }
}
