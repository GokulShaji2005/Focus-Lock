package com.example.focuslock2o.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class PreferenceManager(private val context: Context) {

    private val lockedAppKey = stringSetPreferencesKey("locked_apps")

    val lockedApps: Flow<Set<String>> = context.dataStore.data
        .map { preferences ->
            preferences[lockedAppKey] ?: emptySet()
        }

    suspend fun toggleAppLock(packageName: String) {
        context.dataStore.edit { preferences ->
            val currentLocked = preferences[lockedAppKey] ?: emptySet()
            if (currentLocked.contains(packageName)) {
                preferences[lockedAppKey] = currentLocked - packageName
            } else {
                preferences[lockedAppKey] = currentLocked + packageName
            }
        }
    }

    suspend fun clearAllLocks() {
        context.dataStore.edit { preferences ->
            preferences[lockedAppKey] = emptySet()
        }
    }
}
