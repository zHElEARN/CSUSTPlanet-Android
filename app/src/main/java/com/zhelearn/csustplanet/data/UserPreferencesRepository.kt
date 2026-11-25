package com.zhelearn.csustplanet.data

import android.app.UiModeManager
import android.content.Context
import android.os.Build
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
    private val appContext = context.applicationContext
    private val dataStore = appContext.userPreferencesDataStore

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
        val mode = ThemeMode.entries.firstOrNull { it.preferenceValue == value } ?: ThemeMode.System
        syncSystemNightMode(mode)
        return mode
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { preferences ->
            preferences[themeModeKey] = mode.preferenceValue
        }
        syncSystemNightMode(mode)
    }

    private fun syncSystemNightMode(mode: ThemeMode) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val systemMode = when (mode) {
            ThemeMode.System -> UiModeManager.MODE_NIGHT_AUTO
            ThemeMode.Light -> UiModeManager.MODE_NIGHT_NO
            ThemeMode.Dark -> UiModeManager.MODE_NIGHT_YES
        }
        appContext.getSystemService(UiModeManager::class.java).setApplicationNightMode(systemMode)
    }
}
