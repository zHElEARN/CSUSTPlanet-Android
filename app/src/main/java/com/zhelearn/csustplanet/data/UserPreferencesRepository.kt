package com.zhelearn.csustplanet.data

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

internal enum class ThemeMode(val preferenceValue: String) {
    System("system"),
    Light("light"),
    Dark("dark"),
}

private val Context.userPreferencesDataStore by preferencesDataStore(
    name = "user_preferences",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)
private val webVpnKey = booleanPreferencesKey("webvpn_enabled")
private val themeModeKey = stringPreferencesKey("theme_mode")
private val ignoredAppUpdateVersionCodeKey = intPreferencesKey("ignored_app_update_version_code")
private val userAgreementAcceptedKey = booleanPreferencesKey("user_agreement_accepted")

internal class UserPreferencesRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dataStore = appContext.userPreferencesDataStore

    private val preferences = dataStore.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }

    val webVpnEnabled: Flow<Boolean> = preferences.map { it[webVpnKey] ?: false }
    val ignoredAppUpdateVersionCode: Flow<Int?> = preferences.map { it[ignoredAppUpdateVersionCodeKey] }
    val userAgreementAccepted: Flow<Boolean> = preferences.map { it[userAgreementAcceptedKey] ?: false }

    val themeMode: Flow<ThemeMode> = preferences.map { values ->
        ThemeMode.entries.firstOrNull { it.preferenceValue == values[themeModeKey] } ?: ThemeMode.System
    }.onEach(::syncSystemNightMode)

    suspend fun readWebVpnEnabled(): Boolean = webVpnEnabled.first()

    suspend fun setWebVpnEnabled(enabled: Boolean) {
        dataStore.edit { it[webVpnKey] = enabled }
    }

    suspend fun readThemeMode(): ThemeMode = themeMode.first()

    suspend fun acceptUserAgreement() {
        dataStore.edit { it[userAgreementAcceptedKey] = true }
    }

    suspend fun ignoreAppUpdate(versionCode: Int) {
        dataStore.edit { it[ignoredAppUpdateVersionCodeKey] = versionCode }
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
