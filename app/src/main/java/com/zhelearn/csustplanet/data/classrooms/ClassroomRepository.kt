package com.zhelearn.csustplanet.data.classrooms

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.zhelearn.csustkit.Campus
import com.zhelearn.csustkit.ClassroomScheduleQuery
import com.zhelearn.csustkit.EduHelperInterface
import com.zhelearn.csustplanet.data.auth.AuthRepository
import com.zhelearn.csustplanet.data.cache.Cached
import com.zhelearn.csustplanet.data.cache.observeCached
import com.zhelearn.csustplanet.data.cache.writeCached
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
internal data class ClassroomSession(
    val classroom: String,
    val day: Int,
    val start: Int,
    val end: Int,
    val weeks: List<Int>,
    val courseLabel: String,
)

private val scheduleKey = stringPreferencesKey("schedule")

internal class ClassroomRepository(context: Context, private val auth: AuthRepository, edu: Lazy<EduHelperInterface>) {
    private val edu by edu
    private val cache = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { File(context.noBackupFilesDir, "classroom_schedule.preferences_pb") },
    )
    val cachedSchedule: Flow<Cached<List<ClassroomSession>>?> = cache.observeCached<List<ClassroomSession>>(scheduleKey)
        .map { cached -> cached?.takeIf { it.value.all { session -> session.isValid() } } }

    suspend fun query(campus: Campus): List<ClassroomSession> = withContext(Dispatchers.IO) {
        val result = auth.withEducationSession {
            edu.getClassroomSchedule(ClassroomScheduleQuery(campus, null, null, null, null))
        }.map { session ->
            ClassroomSession(session.classroom, session.dayOfWeek.value.toInt(), session.startSection.toInt(),
                session.endSection.toInt(), session.weeks.map { it.toInt() }, session.courseLabel)
        }
        cache.writeCached(scheduleKey, result)
        result
    }

    private fun ClassroomSession.isValid() = day in 0..6 && start >= 1 && end >= start && weeks.all { it >= 1 }
}
