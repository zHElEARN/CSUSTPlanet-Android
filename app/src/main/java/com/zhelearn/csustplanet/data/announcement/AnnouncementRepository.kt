package com.zhelearn.csustplanet.data.announcement

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.zhelearn.csustplanet.BuildConfig
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.OffsetDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal data class Announcement(val id: String, val title: String, val content: String, val isBanner: Boolean, val createdAtMillis: Long)

@Serializable
private data class AnnouncementResponse(val id: String, val title: String, val content: String, val isBanner: Boolean, val createdAt: String)

internal class AnnouncementRepository(context: Context, private val host: String = BuildConfig.PLANET_API_HOST) {
    private val store = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { File(context.noBackupFilesDir, "announcements.preferences_pb") },
    )
    private val readKey = stringSetPreferencesKey("read_ids")
    private val json = Json { ignoreUnknownKeys = true }
    private val requestMutex = Mutex()
    private val mutableAnnouncements = MutableStateFlow<List<Announcement>?>(null)
    val announcements = mutableAnnouncements.asStateFlow()
    val readIds: Flow<Set<String>> = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[readKey] ?: emptySet() }

    suspend fun loadInitial() = requestMutex.withLock {
        if (mutableAnnouncements.value == null) fetchAnnouncements()
    }

    suspend fun refresh() = requestMutex.withLock { fetchAnnouncements() }

    private suspend fun fetchAnnouncements() = withContext(Dispatchers.IO) {
        val connection = URL("$host/v1/config/announcements").openConnection() as HttpURLConnection
        val body = try {
            val status = connection.responseCode
            if (status !in 200..299) throw IOException("HTTP $status")
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally { connection.disconnect() }
        val records = json.decodeFromString<List<AnnouncementResponse>>(body).map {
            Announcement(it.id, it.title, it.content, it.isBanner, OffsetDateTime.parse(it.createdAt).toInstant().toEpochMilli())
        }
        mutableAnnouncements.value = records
    }

    suspend fun markRead(ids: Set<String>) {
        store.edit { it[readKey] = (it[readKey] ?: emptySet()) + ids }
    }
}
