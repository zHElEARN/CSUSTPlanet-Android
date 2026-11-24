package com.zhelearn.csustplanet.data.grades

import android.content.Context
import android.net.Uri
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.zhelearn.csustkit.CourseGradeQuery
import com.zhelearn.csustkit.DisplayMode
import com.zhelearn.csustkit.EduHelperInterface
import com.zhelearn.csustkit.GradeDetail
import com.zhelearn.csustkit.StudyMode
import com.zhelearn.csustplanet.data.auth.AuthRepository
import com.zhelearn.csustplanet.data.auth.ReloginCaptchaRequester
import com.zhelearn.csustplanet.data.auth.SignedInAccount
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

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
    val detailSource: GradeDetailSource? = null,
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
    val gradeIdentifier: String = "",
    val retakeSemester: String = "",
)

@Serializable
private data class CachedGrades(val username: String, val grades: List<GradeRecord>)

internal data class RefreshedGrades(val account: SignedInAccount, val grades: List<GradeRecord>)

internal class GradeRepository(
    context: Context,
    private val auth: AuthRepository,
    edu: Lazy<EduHelperInterface>,
) {
    private val edu by edu
    private val contentResolver = context.contentResolver
    private val cacheFile = File(context.noBackupFilesDir, "course_grades.preferences_pb")
    private val cache = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { cacheFile },
    )
    private val cacheKey = stringPreferencesKey("cached_grades")
    private val cacheMutex = Mutex()

    @Volatile private var latestGrades: CachedGrades? = null

    fun peekCachedGrades(username: String): List<GradeRecord>? =
        latestGrades?.takeIf { it.username == username }?.grades

    suspend fun readCachedGrades(username: String): List<GradeRecord>? = withContext(Dispatchers.IO) {
        cacheMutex.withLock {
            peekCachedGrades(username)?.let { return@withLock it }
            val saved = try {
                cache.data.first()[cacheKey]?.let { Json.decodeFromString<CachedGrades>(it) }
            } catch (_: IOException) {
                null
            } catch (_: SerializationException) {
                null
            }
            saved?.takeIf { it.username == username }?.also { latestGrades = it }?.grades
        }
    }

    suspend fun refreshGrades(
        requestCaptcha: ReloginCaptchaRequester,
    ): RefreshedGrades = auth.withEducationSession({ edu.isLoggedIn() }, requestCaptcha) { resolveAccount ->
        val grades = edu.getCourseGrades(
            CourseGradeQuery(
                academicYearSemester = null,
                courseNature = null,
                courseName = "",
                displayMode = DisplayMode.BEST_GRADE,
                studyMode = StudyMode.MAJOR,
            ),
        ).map {
            GradeRecord(
                semester = it.semester,
                courseId = it.courseId,
                courseName = it.courseName,
                courseAttribute = it.courseAttribute,
                groupName = it.groupName,
                grade = it.grade,
                credit = it.credit,
                gradePoint = it.gradePoint,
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
        val account = resolveAccount()
        val saved = CachedGrades(account.username, grades)
        cacheMutex.withLock {
            latestGrades = saved
            try {
                cache.edit { it[cacheKey] = Json.encodeToString(saved) }
            } catch (_: IOException) {
                // The successful response remains available in memory.
            }
        }
        RefreshedGrades(account, grades)
    }

    suspend fun getGradeDetail(url: String): GradeDetail = auth.withEducationSession({ edu.isLoggedIn() }) {
        edu.getGradeDetail(url)
    }

    suspend fun exportGrades(username: String, destination: Uri): Boolean = withContext(Dispatchers.IO) {
        val grades = readCachedGrades(username).orEmpty()
        if (grades.isEmpty()) return@withContext false

        val output = contentResolver.openOutputStream(destination, "wt")
            ?: throw IOException("Unable to open the CSV destination")
        output.bufferedWriter(Charsets.UTF_8).use { it.writeGradesCsv(grades) }
        true
    }
}
