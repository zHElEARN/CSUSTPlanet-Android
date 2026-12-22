package com.zhelearn.csustplanet.data.exams

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.zhelearn.csustkit.EduHelperInterface
import com.zhelearn.csustkit.ExamScheduleQuery
import com.zhelearn.csustkit.SemesterOptions
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.auth.AuthRepository
import com.zhelearn.csustplanet.data.cache.Cached
import com.zhelearn.csustplanet.data.cache.observeCached
import com.zhelearn.csustplanet.data.cache.writeCached
import com.zhelearn.csustplanet.data.calendar.SystemCalendarEventDraft
import com.zhelearn.csustplanet.data.calendar.SystemCalendarExporter
import java.io.File
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
internal data class ExamRecord(
    val campus: String,
    val session: String,
    val courseId: String,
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

private val examsKey = stringPreferencesKey("cached_exams")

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
    val cachedExams: Flow<Cached<List<ExamRecord>>?> = cache.observeCached<List<ExamRecord>>(examsKey)
        .map { cached -> cached?.takeIf { it.value.all { exam -> exam.startsAtMillis <= exam.endsAtMillis } } }

    suspend fun getAvailableSemesters(): SemesterOptions = auth.withEducationSession {
        edu.getAvailableSemestersForExamSchedule()
    }

    suspend fun refreshExams(query: ExamScheduleQuery): List<ExamRecord> = withContext(Dispatchers.IO) {
        val exams = auth.withEducationSession { edu.getExamSchedule(query) }
            .sortedBy { it.examStartTime }
            .map {
                ExamRecord(
                    campus = it.campus,
                    session = it.session,
                    courseId = it.courseId,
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
        cache.writeCached(examsKey, exams)
        exams
    }
}

internal suspend fun SystemCalendarExporter.exportExamSchedule(exams: List<ExamRecord>) {
    val drafts = exams
        .filter { it.endsAtMillis >= it.startsAtMillis }
        .map { exam ->
            SystemCalendarEventDraft(
                title = string(R.string.exam_schedule_calendar_event_title, exam.courseName),
                start = Instant.ofEpochMilli(exam.startsAtMillis),
                end = Instant.ofEpochMilli(exam.endsAtMillis),
                description = string(R.string.exam_schedule_calendar_note_teacher, exam.teacher),
                location = exam.examRoom.takeIf { it.isNotBlank() },
            )
        }
    addEvents(
        drafts = drafts,
        suffix = string(R.string.exam_schedule_calendar_suffix),
    )
}
