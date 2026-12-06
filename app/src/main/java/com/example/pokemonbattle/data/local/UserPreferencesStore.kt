package com.example.pokemonbattle.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val lastSyncTimestamp: Long = 0L
)

@Singleton
class UserPreferencesStore @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val lastSyncKey = longPreferencesKey("last_sync_timestamp")

    val preferences: Flow<UserPreferences> = dataStore.data.map { prefs ->
        val modeName = prefs[themeKey] ?: ThemeMode.SYSTEM.name
        val mode = runCatching { ThemeMode.valueOf(modeName) }.getOrDefault(ThemeMode.SYSTEM)
        UserPreferences(
            themeMode = mode,
            lastSyncTimestamp = prefs[lastSyncKey] ?: 0L
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[themeKey] = mode.name }
    }

    suspend fun setLastSyncTimestamp(epochMillis: Long) {
        dataStore.edit { it[lastSyncKey] = epochMillis }
    }
}
