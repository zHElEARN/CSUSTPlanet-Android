package com.zhelearn.csustplanet.data.exams

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.zhelearn.csustkit.EduHelperInterface
import com.zhelearn.csustkit.ExamScheduleQuery
import com.zhelearn.csustkit.SemesterOptions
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
internal data class ExamRecord(
    val courseName: String,
    val examTime: String,
    val startsAtMillis: Long,
    val endsAtMillis: Long,
    val examRoom: String,
    val seatNumber: String,
    val teacher: String,
    val admissionTicketNumber: String,
    val remarks: String,
)

internal class ExamScheduleRepository(
    context: Context,
    private val auth: AuthRepository,
    edu: Lazy<EduHelperInterface>,
) {
    private val edu by edu
    private val cacheFile = File(context.noBackupFilesDir, "exam_schedule.preferences_pb")
    private val cache = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { cacheFile },
    )
    private val cacheKey = stringPreferencesKey("cached_exams")

    suspend fun loadCachedExams(): List<ExamRecord>? = withContext(Dispatchers.IO) {
        try {
            cache.data.first()[cacheKey]?.let { Json.decodeFromString<List<ExamRecord>>(it) }
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        }
    }

    suspend fun getAvailableSemesters(): SemesterOptions = auth.withEducationSession {
        edu.getAvailableSemestersForExamSchedule()
    }

    suspend fun refreshExams(query: ExamScheduleQuery): List<ExamRecord> = withContext(Dispatchers.IO) {
        val exams = auth.withEducationSession { edu.getExamSchedule(query) }
            .sortedBy { it.examStartTime }
            .map {
                ExamRecord(
                    courseName = it.courseName,
                    examTime = it.examTime,
                    startsAtMillis = it.examStartTime.toEpochMilli(),
                    endsAtMillis = it.examEndTime.toEpochMilli(),
                    examRoom = it.examRoom,
                    seatNumber = it.seatNumber,
                    teacher = it.teacher,
                    admissionTicketNumber = it.admissionTicketNumber,
                    remarks = it.remarks,
                )
            }
        try {
            cache.edit { it[cacheKey] = Json.encodeToString(exams) }
        } catch (_: IOException) {
            // The current query can still show the exams.
        }
        exams
    }
}
