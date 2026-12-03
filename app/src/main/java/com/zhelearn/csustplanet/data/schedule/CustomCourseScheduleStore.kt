package com.zhelearn.csustplanet.data.schedule

import androidx.room.withTransaction
import com.zhelearn.csustkit.DayOfWeek
import com.zhelearn.csustkit.dayOfWeek
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.map

internal class CustomCourseScheduleStore(private val database: CustomCourseScheduleDatabase) {
    private val dao = database.schedules()
    val schedules = dao.observeSchedules().map { records -> records.map(CustomScheduleRecord::toSchedule) }

    fun observeSchedule(id: String) = dao.observeSchedule(id).map { it?.toSchedule() }

    suspend fun containsSchedule(id: String): Boolean = dao.containsSchedule(id)

    suspend fun create(name: String, startDate: LocalDate) {
        requireSunday(startDate)
        dao.insertSchedule(CustomScheduleEntity(newId(), name, startDate.toString(), schoolWeekCount(), "", System.currentTimeMillis()))
    }

    suspend fun importSchool(name: String, school: CourseScheduleData) {
        val schedule = CustomScheduleEntity(
            id = newId(),
            name = name,
            startDate = school.startDate,
            weekCount = school.resolvedWeekCount,
            remarks = school.remarks.joinToString("\n"),
            createdAt = System.currentTimeMillis(),
        )
        val courses = school.courses.map { course ->
            CustomCourseEntity(newId(), schedule.id, course.name, course.teacher, course.group)
        }
        val sessions = school.courses.zip(courses).flatMap { (course, entity) ->
            course.sessions.map { it.toEntity(entity.id) }
        }
        database.withTransaction {
            dao.insertSchedule(schedule)
            dao.insertCourses(courses)
            dao.insertSessions(sessions)
        }
    }

    suspend fun deleteSchedule(id: String) = dao.deleteSchedule(id)

    suspend fun updateSchedule(id: String, info: CustomScheduleInfo) {
        val name = requiredName(info.name)
        requireSunday(info.startDate)
        require(info.weekCount in 1..40)
        requireUpdated(dao.updateSchedule(id, name, info.startDate.toString(), info.weekCount, info.remarks))
    }

    suspend fun saveCourse(scheduleId: String, courseId: String?, name: String, teacher: String?, group: String?) {
        val title = requiredName(name)
        val instructor = teacher.normalized()
        val groupName = group.normalized()
        database.withTransaction {
            if (courseId == null) {
                if (!dao.containsSchedule(scheduleId)) throw CustomScheduleException(CustomScheduleIssue.Missing)
                if (findMatchingCourses(scheduleId, title, instructor, groupName).isNotEmpty()) {
                    throw CustomScheduleException(CustomScheduleIssue.DuplicateCourse)
                }
                dao.insertCourses(listOf(CustomCourseEntity(newId(), scheduleId, title, instructor, groupName)))
            } else {
                requireCourse(scheduleId, courseId)
                if (findMatchingCourses(scheduleId, title, instructor, groupName, excludingCourseId = courseId).isNotEmpty()) {
                    throw CustomScheduleException(CustomScheduleIssue.DuplicateCourse)
                }
                requireUpdated(dao.updateCourse(scheduleId, courseId, title, instructor, groupName))
            }
        }
    }

    suspend fun addCourseWithSession(
        scheduleId: String,
        name: String,
        teacher: String?,
        group: String?,
        session: ScheduleSession,
    ) {
        val title = requiredName(name)
        if (session.start > session.end) throw CustomScheduleException(CustomScheduleIssue.SectionRange)
        if (session.weeks.isEmpty()) throw CustomScheduleException(CustomScheduleIssue.EmptyWeeks)
        require(session.hasValidFields())
        val instructor = teacher.normalized()
        val groupName = group.normalized()
        val classroom = session.classroom.normalized()
        val weeks = session.weeks.distinct().sorted()
        database.withTransaction {
            if (!dao.containsSchedule(scheduleId)) throw CustomScheduleException(CustomScheduleIssue.Missing)
            val matchingCourses = findMatchingCourses(scheduleId, title, instructor, groupName)
            val targetCourseId = if (matchingCourses.isNotEmpty()) {
                if (hasMatchingSession(matchingCourses.map { it.id }, session.day, session.start, session.end, classroom, weeks)) {
                    throw CustomScheduleException(CustomScheduleIssue.DuplicateSession)
                }
                matchingCourses.first().id
            } else {
                newId().also { courseId ->
                    dao.insertCourses(listOf(CustomCourseEntity(courseId, scheduleId, title, instructor, groupName)))
                }
            }
            dao.insertSessions(listOf(session.copy(weeks = weeks, classroom = classroom).toEntity(targetCourseId)))
        }
    }

    suspend fun deleteCourse(scheduleId: String, courseId: String) = dao.deleteCourse(scheduleId, courseId)

    suspend fun saveSession(scheduleId: String, courseId: String, sessionId: String?, session: ScheduleSession) {
        if (session.start > session.end) throw CustomScheduleException(CustomScheduleIssue.SectionRange)
        require(session.hasValidFields())
        val classroom = session.classroom.normalized()
        database.withTransaction {
            requireCourse(scheduleId, courseId)
            if (sessionId == null) {
                dao.insertSessions(listOf(session.copy(classroom = classroom).toEntity(courseId)))
            } else {
                requireUpdated(dao.updateSession(courseId, sessionId, session.day, session.start, session.end, classroom, SessionWeeks(session.weeks)))
            }
        }
    }

    suspend fun deleteSession(scheduleId: String, courseId: String, sessionId: String) {
        database.withTransaction {
            requireCourse(scheduleId, courseId)
            dao.deleteSession(courseId, sessionId)
        }
    }

    private suspend fun requireCourse(scheduleId: String, courseId: String) {
        if (!dao.containsCourse(scheduleId, courseId)) throw CustomScheduleException(CustomScheduleIssue.Missing)
    }

    private suspend fun findMatchingCourses(
        scheduleId: String,
        name: String,
        teacher: String?,
        groupName: String?,
        excludingCourseId: String? = null,
    ): List<CustomCourseEntity> =
        dao.findCoursesByName(scheduleId, name).filter { candidate ->
            candidate.id != excludingCourseId &&
                candidate.teacher.normalized() == teacher &&
                candidate.groupName.normalized() == groupName
        }

    private suspend fun hasMatchingSession(
        courseIds: List<String>,
        day: Int,
        start: Int,
        end: Int,
        classroom: String?,
        normalizedWeeks: List<Int>,
    ): Boolean {
        if (courseIds.isEmpty()) return false
        return dao.findSessions(courseIds, day, start, end).any { existing ->
            existing.classroom.normalized() == classroom &&
                existing.weeks.values.distinct().sorted() == normalizedWeeks
        }
    }
}

private fun CustomScheduleRecord.toSchedule() = CustomCourseSchedule(
    id = schedule.id,
    name = schedule.name,
    startDate = schedule.startDate,
    weekCount = schedule.weekCount,
    remarks = schedule.remarks,
    createdAt = schedule.createdAt,
    courses = courses.map { record ->
        CustomCourse(
            id = record.course.id,
            name = record.course.name,
            teacher = record.course.teacher,
            group = record.course.groupName,
            sessions = record.sessions.map {
                CustomSession(it.id, ScheduleSession(it.weeks.values, it.startSection, it.endSection, it.day, it.classroom))
            },
        )
    },
)

private fun ScheduleSession.toEntity(courseId: String) =
    CustomSessionEntity(newId(), courseId, day, start, end, classroom, SessionWeeks(weeks))

private fun requireSunday(date: LocalDate) {
    if (dayOfWeek(date.toCalendarDate()) != DayOfWeek.SUNDAY) throw CustomScheduleException(CustomScheduleIssue.NotSunday)
}

private fun requireUpdated(count: Int) {
    if (count == 0) throw CustomScheduleException(CustomScheduleIssue.Missing)
}

private fun requiredName(name: String): String = name.trim().ifEmpty { throw CustomScheduleException(CustomScheduleIssue.BlankName) }
private fun String?.normalized(): String? = this?.trim()?.takeIf(String::isNotEmpty)
private fun newId(): String = UUID.randomUUID().toString()
