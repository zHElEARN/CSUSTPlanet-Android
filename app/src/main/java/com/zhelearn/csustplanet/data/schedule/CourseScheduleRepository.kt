package com.zhelearn.csustplanet.data.schedule

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.zhelearn.csustkit.DayOfWeek
import com.zhelearn.csustkit.EduHelperInterface
import com.zhelearn.csustkit.normalizeSemesterStartDate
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
internal data class ScheduleSession(val weeks: List<Int>, val start: Int, val end: Int, val day: Int, val classroom: String?)
@Serializable
internal data class ScheduleCourse(val name: String, val teacher: String?, val group: String?, val sessions: List<ScheduleSession>)
@Serializable
internal data class SchoolSchedule(val semester: String?, val startDate: String, val courses: List<ScheduleCourse>, val remarks: List<String>)

internal class CourseScheduleRepository(context: Context, private val auth: AuthRepository, edu: Lazy<EduHelperInterface>) {
    private val edu by edu
    private val cache = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { File(context.noBackupFilesDir, "course_schedule.preferences_pb") },
    )
    private val key = stringPreferencesKey("schedule")
    suspend fun cached(): SchoolSchedule? = withContext(Dispatchers.IO) {
        try { cache.data.first()[key]?.let { Json.decodeFromString<SchoolSchedule>(it) } }
        catch (_: IOException) { null } catch (_: SerializationException) { null }
    }
    suspend fun semesters() = auth.withEducationSession { edu.getAvailableSemestersForCourseSchedule() }
    suspend fun refresh(semester: String?): SchoolSchedule = withContext(Dispatchers.IO) {
        val schedule = auth.withEducationSession { edu.getCourseSchedule(semester) }
        val date = auth.withEducationSession { edu.getSemesterStartDate(semester) }
        val start = requireNotNull(normalizeSemesterStartDate(date)).atZone(schoolZone).toLocalDate()

        val result = SchoolSchedule(semester, start.toString(), schedule.courses.map { course ->
            ScheduleCourse(course.courseName, course.teacher, course.groupName, course.sessions.map { session ->
                ScheduleSession(session.weeks.map { it.toInt() }, session.startSection.toInt(), session.endSection.toInt(),
                    if (session.dayOfWeek == DayOfWeek.SUNDAY) 7 else session.dayOfWeek.value.toInt(), session.classroom)
            })
        }, schedule.remarks)
        try { cache.edit { it[key] = Json.encodeToString(result) } } catch (_: IOException) { }
        result
    }
}
