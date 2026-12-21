package com.huawenda.shift

import android.app.Application
import com.huawenda.shift.data.RosterRepository
import com.huawenda.shift.data.local.DataStoreRosterStore
import com.huawenda.shift.data.local.DataStoreThemeStore
import com.huawenda.shift.data.local.ThemeStore

class ShiftApplication : Application() {
    lateinit var repository: RosterRepository
        private set
    lateinit var themeStore: ThemeStore
        private set

    override fun onCreate() {
        super.onCreate()
        repository = RosterRepository(DataStoreRosterStore(this))
        themeStore = DataStoreThemeStore(this)
    }
}
