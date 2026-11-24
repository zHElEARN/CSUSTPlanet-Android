package com.zhelearn.csustplanet.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen

internal enum class ThemeMode(val preferenceValue: String) {
    System("system"),
    Light("light"),
    Dark("dark"),
}

private val Context.userPreferencesDataStore by preferencesDataStore(name = "user_preferences")
private val themeModeKey = stringPreferencesKey("theme_mode")

internal class UserPreferencesRepository(context: Context) {
    private val dataStore = context.applicationContext.userPreferencesDataStore

    val themeMode: Flow<ThemeMode> = dataStore.data
        .map { preferences ->
            val value = preferences[themeModeKey]
            ThemeMode.entries.firstOrNull { it.preferenceValue == value } ?: ThemeMode.System
        }
        .retryWhen { cause, attempt ->
            if (cause !is IOException) return@retryWhen false
            if (attempt == 0L) emit(ThemeMode.System)
            delay(1_000)
            true
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { preferences ->
            preferences[themeModeKey] = mode.preferenceValue
        }
    }
}
