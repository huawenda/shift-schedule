package com.huawenda.shift

import android.app.Application
import com.huawenda.shift.data.RosterRepository
import com.huawenda.shift.data.local.DataStoreRosterStore

class ShiftApplication : Application() {
    lateinit var repository: RosterRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = RosterRepository(DataStoreRosterStore(this))
    }
}
