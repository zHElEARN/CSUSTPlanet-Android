package com.zhelearn.csustplanet.data.chaoxing

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.zhelearn.csustkit.ChaoxingAssignmentStatus
import com.zhelearn.csustkit.ChaoxingHelperInterface
import com.zhelearn.csustplanet.data.auth.AuthRepository
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Serializable
internal data class AssignmentRecord(
    val title: String,
    val courseName: String,
    val status: ChaoxingAssignmentStatus,
    val deadlineMillis: Long?,
    val iconUrl: String,
    val detailUrl: String,
) {
    val isCompleted: Boolean get() = status == ChaoxingAssignmentStatus.COMPLETED
}

internal class ChaoxingAssignmentsRepository(
    context: Context,
    private val auth: AuthRepository,
    chaoxing: Lazy<ChaoxingHelperInterface>,
) {
    private val chaoxing by chaoxing
    private val cacheFile = File(context.noBackupFilesDir, "chaoxing_assignments.preferences_pb")
    private val cache = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { cacheFile },
    )
    private val cacheKey = stringPreferencesKey("cached_assignments")

    suspend fun loadCachedAssignments(): List<AssignmentRecord>? = withContext(Dispatchers.IO) {
        try {
            cache.data.first()[cacheKey]?.let { Json.decodeFromString<List<AssignmentRecord>>(it) }
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        }
    }

    suspend fun refreshAssignments(): List<AssignmentRecord> = withContext(Dispatchers.IO) {
        val assignments = auth.withChaoxingSession { chaoxing.getAssignments() }.map {
            AssignmentRecord(
                title = it.title,
                courseName = it.courseName,
                status = it.status,
                deadlineMillis = it.deadline?.toEpochMilli(),
                iconUrl = it.iconUrl,
                detailUrl = it.detailUrl,
            )
        }
        try {
            cache.edit { it[cacheKey] = Json.encodeToString(assignments) }
        } catch (_: IOException) {
            // The current query can still show the assignments.
        }
        assignments
    }
}
