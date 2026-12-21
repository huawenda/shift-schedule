package com.huawenda.shift.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.rosterDataStore by preferencesDataStore(name = "shift_roster")

class DataStoreRosterStore(private val context: Context) : RosterStore {
    private val key = stringPreferencesKey("roster_json")
    private val corruptKey = stringPreferencesKey("roster_json_corrupt")

    override suspend fun read(): String? = context.rosterDataStore.data.map { it[key] }.first()

    override suspend fun write(text: String) {
        context.rosterDataStore.edit { it[key] = text }
    }

    override suspend fun keepCorrupt(text: String) {
        context.rosterDataStore.edit { it[corruptKey] = text }
    }

    override suspend fun readCorrupt(): String? = context.rosterDataStore.data.map { it[corruptKey] }.first()
}
