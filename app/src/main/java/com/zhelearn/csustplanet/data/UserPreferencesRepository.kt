package com.zhelearn.csustplanet.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.first

internal enum class ThemeMode(val preferenceValue: String) {
    System("system"),
    Light("light"),
    Dark("dark"),
}

private val Context.userPreferencesDataStore by preferencesDataStore(name = "user_preferences")
private val webVpnKey = booleanPreferencesKey("webvpn_enabled")
private val themeModeKey = stringPreferencesKey("theme_mode")

internal class UserPreferencesRepository(context: Context) {
    private val dataStore = context.applicationContext.userPreferencesDataStore

    suspend fun readWebVpnEnabled(): Boolean = try {
        dataStore.data.first()[webVpnKey] ?: false
    } catch (_: IOException) {
        false
    }

    suspend fun setWebVpnEnabled(enabled: Boolean) {
        dataStore.edit { it[webVpnKey] = enabled }
    }

    suspend fun readThemeMode(): ThemeMode {
        val value = try {
            dataStore.data.first()[themeModeKey]
        } catch (_: IOException) {
            null
        }
        return ThemeMode.entries.firstOrNull { it.preferenceValue == value } ?: ThemeMode.System
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { preferences ->
            preferences[themeModeKey] = mode.preferenceValue
        }
    }
}
