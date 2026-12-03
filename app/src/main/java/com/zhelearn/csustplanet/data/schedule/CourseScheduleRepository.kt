package com.zhelearn.csustplanet.data.schedule

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room.Room
import com.zhelearn.csustkit.DayOfWeek
import com.zhelearn.csustkit.EduHelperInterface
import com.zhelearn.csustkit.normalizeSemesterStartDate
import com.zhelearn.csustplanet.data.auth.AuthRepository
import com.zhelearn.csustplanet.data.cache.Cached
import com.zhelearn.csustplanet.data.cache.cacheJson
import com.zhelearn.csustplanet.data.cache.writeCached
import java.io.File
import java.io.IOException
import java.time.DateTimeException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException

@Serializable
internal data class ScheduleSession(val weeks: List<Int>, val start: Int, val end: Int, val day: Int, val classroom: String?)
@Serializable
internal data class ScheduleCourse(val name: String, val teacher: String?, val group: String?, val sessions: List<ScheduleSession>)
@Serializable
internal data class CourseScheduleData(
    val semester: String?,
    val startDate: String,
    val courses: List<ScheduleCourse>,
    val remarks: List<String>,
    val weekCount: Int? = null,
) {
    val resolvedWeekCount: Int get() = weekCount ?: schoolWeekCount()
}

internal fun ScheduleSession.hasValidFields(): Boolean =
    day in 1..7 && start >= 1 && end >= start && weeks.all { it >= 1 }

private val scheduleKey = stringPreferencesKey("schedule")
private val currentScheduleKey = stringPreferencesKey("current_schedule_id")

private data class CourseSchedulePreferences(
    val school: Cached<CourseScheduleData>?,
    val currentScheduleId: String?,
)

internal class CourseScheduleRepository(context: Context, private val auth: AuthRepository, edu: Lazy<EduHelperInterface>) {
    private val edu by edu
    private val cache = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { File(context.noBackupFilesDir, "course_schedule.preferences_pb") },
    )
    val customSchedules = CustomCourseScheduleStore(
        Room.databaseBuilder(context, CustomCourseScheduleDatabase::class.java, "custom_course_schedules.db").build(),
    )

    // Keep selection checks and deletion ordered across Room and DataStore.
    private val selectionMutex = Mutex()
    private val preferences = cache.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { CourseSchedulePreferences(readSchoolSchedule(it), it[currentScheduleKey]) }
        .distinctUntilChanged()

    val settings = combine(
        preferences,
        customSchedules.schedules.map { Result.success(it) }.catch { error ->
            if (error !is Exception) throw error
            emit(Result.failure(error))
        },
    ) { prefs, custom ->
        CourseScheduleSettings(prefs.school, custom.getOrDefault(emptyList()), prefs.currentScheduleId, custom.isFailure)
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeCourseSchedule = preferences.flatMapLatest { prefs ->
        val id = prefs.currentScheduleId
        if (id == null) {
            val school = prefs.school
            flowOf(ActiveCourseSchedule(null, school?.value?.semester, school?.value, school?.cachedAt))
        } else {
            customSchedules.observeSchedule(id).map { schedule ->
                ActiveCourseSchedule(
                    customId = id,
                    name = schedule?.name,
                    data = schedule?.toScheduleData(),
                    customCourseIds = schedule?.courses?.map { it.id }.orEmpty(),
                )
            }.catch { error ->
                if (error !is Exception) throw error
                emit(ActiveCourseSchedule(id, null, null))
            }
        }
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    suspend fun importSchoolSchedule(name: String) {
        val school = readSchoolSchedule(cache.data.first())?.value
            ?: throw CustomScheduleException(CustomScheduleIssue.NoSchool)
        customSchedules.importSchool(name, school)
    }

    suspend fun activateSchedule(id: String?) {
        selectionMutex.withLock {
            withContext(NonCancellable) {
                if (id != null && !customSchedules.containsSchedule(id)) {
                    throw CustomScheduleException(CustomScheduleIssue.Missing)
                }
                cache.edit { preferences ->
                    if (id == null) preferences.remove(currentScheduleKey)
                    else preferences[currentScheduleKey] = id
                }
            }
        }
    }

    suspend fun deleteCustomSchedule(id: String) {
        selectionMutex.withLock {
            withContext(NonCancellable) {
                if (cache.data.first()[currentScheduleKey] == id) throw CustomScheduleException(CustomScheduleIssue.Active)
                customSchedules.deleteSchedule(id)
            }
        }
    }

    suspend fun semesters() = auth.withEducationSession { edu.getAvailableSemestersForCourseSchedule() }
    suspend fun refresh(semester: String?): CourseScheduleData = withContext(Dispatchers.IO) {
        val schedule = auth.withEducationSession { edu.getCourseSchedule(semester) }
        val date = auth.withEducationSession { edu.getSemesterStartDate(semester) }
        val start = requireNotNull(normalizeSemesterStartDate(date)).atZone(schoolZone).toLocalDate()

        val result = CourseScheduleData(semester, start.toString(), schedule.courses.map { course ->
            ScheduleCourse(course.courseName, course.teacher, course.groupName, course.sessions.map { session ->
                ScheduleSession(session.weeks.map { it.toInt() }, session.startSection.toInt(), session.endSection.toInt(),
                    if (session.dayOfWeek == DayOfWeek.SUNDAY) 7 else session.dayOfWeek.value.toInt(), session.classroom)
            })
        }, schedule.remarks)
        cache.writeCached(scheduleKey, result)
        result
    }

    private fun readSchoolSchedule(preferences: Preferences): Cached<CourseScheduleData>? {
        val encoded = preferences[scheduleKey] ?: return null
        return try {
            cacheJson.decodeFromString<Cached<CourseScheduleData>>(encoded).takeIf { it.value.isValidSchoolSchedule() }
        } catch (_: SerializationException) {
            null
        }
    }

    private fun CourseScheduleData.isValidSchoolSchedule(): Boolean = try {
        LocalDate.parse(startDate)
        weekCount == null && courses.all { course -> course.sessions.all(ScheduleSession::hasValidFields) }
    } catch (_: DateTimeException) {
        false
    }
}
