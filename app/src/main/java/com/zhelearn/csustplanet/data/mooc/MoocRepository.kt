package com.zhelearn.csustplanet.data.mooc

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.*
import com.zhelearn.csustkit.MoocCourse
import com.zhelearn.csustkit.MoocHelperInterface
import com.zhelearn.csustplanet.data.auth.AuthRepository
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Serializable
internal data class CourseRecord(val id: String, val name: String, val number: String?, val department: String?, val teacher: String?) {
    fun toMooc() = MoocCourse(id, name, number, department, teacher)
}
@Serializable
internal data class MoocAssignmentRecord(val id: Long, val title: String, val publisher: String, val canSubmit: Boolean, val submitted: Boolean, val deadline: Long, val start: Long) {
    fun isSubmittable(now: Long) = canSubmit && !submitted && deadline >= now
}
@Serializable
internal data class AssignmentGroup(val course: CourseRecord, val assignments: List<MoocAssignmentRecord>)
@Serializable
internal data class CachedAssignments(val value: List<AssignmentGroup>, val cachedAt: Long)

internal class MoocRepository(context: Context, private val auth: AuthRepository, helper: Lazy<MoocHelperInterface>) {
    private val mooc by helper
    private val cache = PreferenceDataStoreFactory.create(corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }) {
        File(context.noBackupFilesDir, "mooc_assignments.preferences_pb")
    }
    private val key = stringPreferencesKey("assignments")
    val cachedGroups = cache.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }.map { preferences ->
        try { preferences[key]?.let { Json.decodeFromString<CachedAssignments>(it) } }
        catch (_: SerializationException) { null }
    }
    suspend fun courses(): List<CourseRecord> = auth.withMoocSession { mooc.getCourses() }.map { it.record() }
    suspend fun assignments(course: CourseRecord): List<MoocAssignmentRecord> = auth.withMoocSession {
        mooc.getCourseAssignments(course.toMooc())
    }.map { MoocAssignmentRecord(it.id, it.title, it.publisher, it.canSubmit, it.submitStatus, it.deadline.toEpochMilli(), it.startTime.toEpochMilli()) }
    suspend fun refreshGroups(): List<AssignmentGroup> {
        val courses = auth.withMoocSession { mooc.getCoursesWithPendingAssignments() }.map { it.record() }
        val groups = courses.map { AssignmentGroup(it, assignments(it)) }
        try { cache.edit { it[key] = Json.encodeToString(CachedAssignments(groups, System.currentTimeMillis())) } } catch (_: IOException) { }
        return groups
    }
    private fun MoocCourse.record() = CourseRecord(id, name, number, department, teacher)
}
