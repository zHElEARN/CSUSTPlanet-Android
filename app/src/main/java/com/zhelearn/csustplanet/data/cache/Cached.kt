package com.zhelearn.csustplanet.data.cache

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Serializable
internal data class Cached<T>(val value: T, val cachedAt: Long)

@PublishedApi
internal val cacheJson = Json

internal inline fun <reified T> DataStore<Preferences>.observeCached(key: Preferences.Key<String>): Flow<Cached<T>?> =
    data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { preferences ->
            preferences[key]?.let { encoded ->
                try {
                    cacheJson.decodeFromString<Cached<T>>(encoded)
                } catch (_: SerializationException) {
                    null
                }
            }
        }

internal suspend inline fun <reified T> DataStore<Preferences>.readCached(key: Preferences.Key<String>): Cached<T>? =
    observeCached<T>(key).first()

internal suspend inline fun <reified T> DataStore<Preferences>.writeCached(
    key: Preferences.Key<String>,
    value: T,
    cachedAt: Long = System.currentTimeMillis(),
) {
    val saved = Cached(value, cachedAt)
    edit { preferences -> preferences[key] = cacheJson.encodeToString(saved) }
}

internal fun cacheKey(name: String): Preferences.Key<String> = stringPreferencesKey(name)
