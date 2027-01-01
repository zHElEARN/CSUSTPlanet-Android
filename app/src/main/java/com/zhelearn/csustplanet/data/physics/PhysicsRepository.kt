package com.zhelearn.csustplanet.data.physics

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.zhelearn.csustkit.ConnectionMode
import com.zhelearn.csustkit.CsustSession
import com.zhelearn.csustkit.PhysicsExperimentHelper
import com.zhelearn.csustkit.PhysicsExperimentHelperInterface
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.auth.AccountCredentials
import com.zhelearn.csustplanet.data.auth.AuthRepository
import com.zhelearn.csustplanet.data.auth.EncryptedSessionStore
import com.zhelearn.csustplanet.data.auth.SavedSession
import com.zhelearn.csustplanet.data.cache.Cached
import com.zhelearn.csustplanet.data.cache.cacheKey
import com.zhelearn.csustplanet.data.cache.observeCached
import com.zhelearn.csustplanet.data.cache.writeCached
import com.zhelearn.csustplanet.data.calendar.SystemCalendarEventDraft
import com.zhelearn.csustplanet.data.calendar.SystemCalendarExporter
import java.io.File
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
internal data class PhysicsCourse(val id: Long, val name: String, val batch: String, val teacher: String,
    val location: String, val start: Long, val end: Long, val hours: Long, val week: Long, val day: Int)
internal data class PhysicsGrade(val courseCode: String, val courseName: String, val item: String, val preview: Long?, val operation: Long?, val report: Long?, val total: Long)
internal class PhysicsNotLoggedIn : Exception("未登录大物实验")

internal class PhysicsRepository(context: Context, private val mode: () -> ConnectionMode, private val auth: AuthRepository,
    private val session: Lazy<CsustSession>) {
    private val credentials = EncryptedSessionStore(context, "physics_session.preferences_pb", "csustplanet.physics.session")
    private val cache = PreferenceDataStoreFactory.create(corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { File(context.noBackupFilesDir, "physics_schedule.preferences_pb") })
    private val key = cacheKey("schedule")
    private var helper: PhysicsExperimentHelperInterface? = null
    private val loginClosedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val loginClosed = loginClosedEvents.asSharedFlow()
    fun loginClosed() { loginClosedEvents.tryEmit(Unit) }
    val cachedSchedule: Flow<Cached<List<PhysicsCourse>>?> = cache.observeCached<List<PhysicsCourse>>(key).map { cached ->
        cached?.takeUnless { snapshot -> snapshot.value.any { it.day !in 0..6 } }
    }
    suspend fun savedCredentials() = withContext(Dispatchers.IO) { credentials.read()?.credentials }
    suspend fun login(username: String, password: String) {
        if (helper == null) {
            auth.exportCookies()
            val currentMode = mode()
            val chosenMode = if (currentMode == ConnectionMode.WEB_VPN && auth.state.value.account != null) currentMode else ConnectionMode.DIRECT
            helper = PhysicsExperimentHelper(chosenMode, session.value)
        }
        helper!!.login(username, password)
        withContext(Dispatchers.IO) { credentials.write(SavedSession(AccountCredentials(username, password), emptyList())) }
    }
    suspend fun refreshSchedule(): List<PhysicsCourse> {
        val data = (helper ?: throw PhysicsNotLoggedIn()).getCourses().map {
            PhysicsCourse(it.id, it.name, it.batch, it.teacher, it.location, it.startTime.toEpochMilli(),
                it.endTime.toEpochMilli(), it.classHours, it.week, it.dayOfWeek.value.toInt())
        }
        cache.writeCached(key, data)
        return data
    }
    suspend fun grades(): List<PhysicsGrade> = (helper ?: throw PhysicsNotLoggedIn()).getCourseGrades().map {
        PhysicsGrade(it.courseCode, it.courseName, it.itemName, it.previewGrade, it.operationGrade, it.reportGrade, it.totalGrade)
    }
}

internal suspend fun SystemCalendarExporter.exportPhysicsSchedule(courses: List<PhysicsCourse>) {
    val drafts = courses
        .filter { it.end >= it.start }
        .map { course ->
            val noteParts = buildList {
                if (course.teacher.isNotBlank()) add(string(R.string.physics_calendar_note_teacher, course.teacher))
                if (course.batch.isNotBlank()) add(string(R.string.physics_batch, course.batch))
                if (course.hours > 0L) add(string(R.string.physics_hours, course.hours))
            }
            SystemCalendarEventDraft(
                title = string(R.string.physics_calendar_event_title, course.name),
                start = Instant.ofEpochMilli(course.start),
                end = Instant.ofEpochMilli(course.end),
                description = noteParts.joinToString("\n").takeIf { it.isNotBlank() },
                location = course.location.takeIf { it.isNotBlank() },
            )
        }
    addEvents(
        drafts = drafts,
        suffix = string(R.string.physics_calendar_suffix),
    )
}
