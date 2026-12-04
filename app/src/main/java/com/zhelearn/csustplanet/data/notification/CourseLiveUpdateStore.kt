package com.zhelearn.csustplanet.data.notification

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.courseLiveUpdateDataStore by preferencesDataStore(
    name = "course_live_updates",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

private val liveUpdateEnabledKey = booleanPreferencesKey("enabled")

internal class CourseLiveUpdateStore(context: Context) {
    private val dataStore = context.applicationContext.courseLiveUpdateDataStore

    val isEnabled: Flow<Boolean> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs -> prefs[liveUpdateEnabledKey] ?: false }

    suspend fun readEnabled(): Boolean = isEnabled.first()

    suspend fun setEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[liveUpdateEnabledKey] = enabled
        }
    }
}
