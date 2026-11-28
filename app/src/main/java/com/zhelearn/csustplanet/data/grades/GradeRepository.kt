package com.zhelearn.csustplanet.data.grades

import android.content.Context
import android.net.Uri
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.zhelearn.csustkit.CourseGrade
import com.zhelearn.csustkit.CourseGradeQuery
import com.zhelearn.csustkit.CourseNature
import com.zhelearn.csustkit.DisplayMode
import com.zhelearn.csustkit.EduHelperInterface
import com.zhelearn.csustkit.GradeDetail
import com.zhelearn.csustkit.StudyMode
import com.zhelearn.csustplanet.data.auth.AuthRepository
import com.zhelearn.csustplanet.data.cache.Cached
import com.zhelearn.csustplanet.data.cache.observeCached
import com.zhelearn.csustplanet.data.cache.writeCached
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
internal data class GradeRecord(
    val semester: String,
    val courseId: String,
    val courseName: String,
    val courseAttribute: String,
    val groupName: String,
    val grade: Long,
    val credit: Double,
    val gradePoint: Double,
    val courseNatureCode: String,
    val detailSource: GradeDetailSource,
)

@Serializable
internal data class GradeDetailSource(
    val url: String,
    val totalHours: Double,
    val studyMode: String,
    val courseNature: String,
    val courseCategory: String,
    val assessmentMethod: String,
    val examNature: String,
    val gradeIdentifier: String,
    val retakeSemester: String,
)

internal class GradeRepository(
    context: Context,
    private val auth: AuthRepository,
    edu: Lazy<EduHelperInterface>,
    private val onGradesSaved: suspend () -> Unit,
) {
    private val edu by edu
    private val refreshMutex = Mutex()
    private val contentResolver = context.contentResolver
    private val cacheFile = File(context.noBackupFilesDir, "course_grades.preferences_pb")
    private val cache = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { cacheFile },
    )
    private val cacheKey = stringPreferencesKey("cached_grades")
    val cachedGrades: Flow<Cached<List<GradeRecord>>?> = cache.observeCached<List<GradeRecord>>(cacheKey)
        .map { cached -> cached?.takeIf { it.value.all(GradeRecord::hasKnownCourseNature) } }

    suspend fun loadCachedGrades(): Cached<List<GradeRecord>>? = withContext(Dispatchers.IO) { cachedGrades.first() }

    suspend fun refreshGrades() = withContext(Dispatchers.IO) {
        refreshMutex.withLock {
            cache.writeCached(cacheKey, fetchGrades())
        }
        onGradesSaved()
    }

    private suspend fun fetchGrades(): List<GradeRecord> =
        auth.withEducationSession {
            edu.getCourseGrades(
                CourseGradeQuery(
                    academicYearSemester = null,
                    courseNature = null,
                    courseName = "",
                    displayMode = DisplayMode.BEST_GRADE,
                    studyMode = StudyMode.MAJOR,
                ),
            )
        }.map {
            GradeRecord(
                semester = it.semester,
                courseId = it.courseId,
                courseName = it.courseName,
                courseAttribute = it.courseAttribute,
                groupName = it.groupName,
                grade = it.grade,
                credit = it.credit,
                gradePoint = it.gradePoint,
                courseNatureCode = it.courseNature.name,
                detailSource = GradeDetailSource(
                    url = it.gradeDetailUrl,
                    totalHours = it.totalHours,
                    studyMode = it.studyMode,
                    courseNature = it.courseNature.displayName(),
                    courseCategory = it.courseCategory,
                    assessmentMethod = it.assessmentMethod,
                    examNature = it.examNature,
                    gradeIdentifier = it.gradeIdentifier,
                    retakeSemester = it.retakeSemester,
                ),
            )
        }

    suspend fun getGradeDetail(url: String): GradeDetail = auth.withEducationSession {
        edu.getGradeDetail(url)
    }

    suspend fun exportGrades(destination: Uri): Boolean = withContext(Dispatchers.IO) {
        val grades = loadCachedGrades()?.value.orEmpty()
        if (grades.isEmpty()) return@withContext false

        val output = contentResolver.openOutputStream(destination, "wt")
            ?: throw IOException("Unable to open the CSV destination")
        output.bufferedWriter(Charsets.UTF_8).use { it.writeGradesCsv(grades) }
        true
    }

}

private fun GradeRecord.hasKnownCourseNature() = CourseNature.entries.any { it.name == courseNatureCode }

internal fun List<GradeRecord>.toRustGrades(): List<CourseGrade> = map { grade ->
    val detail = grade.detailSource
    CourseGrade(
        semester = grade.semester,
        courseId = grade.courseId,
        courseName = grade.courseName,
        groupName = grade.groupName,
        grade = grade.grade,
        gradeDetailUrl = detail.url,
        studyMode = detail.studyMode,
        gradeIdentifier = detail.gradeIdentifier,
        credit = grade.credit,
        totalHours = detail.totalHours,
        gradePoint = grade.gradePoint,
        retakeSemester = detail.retakeSemester,
        assessmentMethod = detail.assessmentMethod,
        examNature = detail.examNature,
        courseAttribute = grade.courseAttribute,
        courseNature = CourseNature.valueOf(grade.courseNatureCode),
        courseCategory = detail.courseCategory,
    )
}
