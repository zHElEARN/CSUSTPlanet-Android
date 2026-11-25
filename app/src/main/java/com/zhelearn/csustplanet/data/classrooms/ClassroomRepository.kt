package com.zhelearn.csustplanet.data.classrooms

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.zhelearn.csustkit.Campus
import com.zhelearn.csustkit.ClassroomScheduleQuery
import com.zhelearn.csustkit.EduHelperInterface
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
internal data class ClassroomSession(
    val classroom: String,
    val day: Int,
    val start: Int,
    val end: Int,
    val weeks: List<Int>,
    val courseLabel: String,
)

internal class ClassroomRepository(context: Context, private val auth: AuthRepository, edu: Lazy<EduHelperInterface>) {
    private val edu by edu
    private val cache = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { File(context.noBackupFilesDir, "classroom_schedule.preferences_pb") },
    )
    private val key = stringPreferencesKey("schedule")

    suspend fun cached(): List<ClassroomSession>? = withContext(Dispatchers.IO) {
        try { cache.data.first()[key]?.let { Json.decodeFromString<List<ClassroomSession>>(it) } }
        catch (_: IOException) { null } catch (_: SerializationException) { null }
    }

    suspend fun query(campus: Campus): List<ClassroomSession> = withContext(Dispatchers.IO) {
        val result = auth.withEducationSession {
            edu.getClassroomSchedule(ClassroomScheduleQuery(campus, null, null, null, null))
        }.map { session ->
            ClassroomSession(session.classroom, session.dayOfWeek.value.toInt(), session.startSection.toInt(),
                session.endSection.toInt(), session.weeks.map { it.toInt() }, session.courseLabel)
        }
        try { cache.edit { it[key] = Json.encodeToString(result) } } catch (_: IOException) { }
        result
    }
}
