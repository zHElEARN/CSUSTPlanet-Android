package com.zhelearn.csustplanet.data.schedule

import androidx.annotation.StringRes
import com.zhelearn.csustkit.Campus
import com.zhelearn.csustkit.ChaoxingAssignment
import com.zhelearn.csustkit.ElectricityRecord
import com.zhelearn.csustkit.predictExhaustionDate
import com.zhelearn.csustkit.timeRange
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.electricity.Dorm
import com.zhelearn.csustplanet.data.electricity.Reading
import com.zhelearn.csustplanet.data.exams.ExamRecord
import com.zhelearn.csustplanet.data.mooc.AssignmentGroup
import com.zhelearn.csustplanet.data.physics.PhysicsCourse
import java.time.Instant
import java.time.LocalDate

private val weekdays = listOf(
    R.string.schedule_weekday_sunday, R.string.schedule_weekday_monday, R.string.schedule_weekday_tuesday,
    R.string.schedule_weekday_wednesday, R.string.schedule_weekday_thursday,
    R.string.schedule_weekday_friday, R.string.schedule_weekday_saturday,
)

internal fun courseEvents(active: ActiveCourseSchedule): List<ScheduleEvent> {
    val schedule = active.data ?: return emptyList()
    val start = LocalDate.parse(schedule.startDate).toCalendarDate()
    val rustCourses = schedule.toRustCourses()
    val weekCount = schedule.resolvedWeekCount
    val scheduleKey = active.customId?.let { "custom:$it" } ?: "default:${schedule.semester ?: "unknown"}"
    return buildList {
        schedule.courses.forEachIndexed { courseIndex, course ->
            val courseKey = listOf(courseIndex, course.name, course.group.orEmpty(), course.teacher.orEmpty()).joinToString(":")
            course.sessions.forEachIndexed { sessionIndex, session ->
                val day = session.day % 7
                val sessionKey = listOf(sessionIndex, day, session.start, session.end, session.classroom.orEmpty(),
                    session.weeks.sorted().joinToString(",")).joinToString(":")
                session.weeks.toSet().filter { it in 1..weekCount }.sorted().forEach { week ->
                    val range = timeRange(rustCourses[courseIndex].sessions[sessionIndex], week.toLong(), start)
                        ?: return@forEach
                    add(ScheduleEvent(
                        id = stableId("course", scheduleKey, courseKey, sessionKey, "week-$week"),
                        kind = ScheduleEventKind.Course,
                        start = range.start,
                        end = range.end,
                        title = ScheduleText.Literal(course.name),
                        subtitle = course.teacher,
                        location = session.classroom,
                        details = listOfNotNull(
                            detail(R.string.schedule_field_timetable, active.name),
                            detail(R.string.schedule_field_week, R.string.schedule_course_week, week),
                            detail(R.string.schedule_field_weekday, weekdays[day]),
                            detail(R.string.schedule_field_sections, R.string.schedule_sections, session.start, session.end),
                            detail(R.string.schedule_field_group, course.group),
                        ),
                    ))
                }
            }
        }
    }
}

internal fun physicsEvents(courses: List<PhysicsCourse>): List<ScheduleEvent> = courses.mapNotNull { course ->
    if (course.end <= course.start) return@mapNotNull null
    ScheduleEvent(
        id = stableId("physicsExperiment", course.id, course.start, course.end),
        kind = ScheduleEventKind.PhysicsExperiment,
        start = Instant.ofEpochMilli(course.start),
        end = Instant.ofEpochMilli(course.end),
        title = ScheduleText.Literal(course.name),
        subtitle = course.teacher.ifEmpty { null },
        location = course.location.ifEmpty { null },
        details = listOfNotNull(
            detail(R.string.schedule_field_batch, course.batch),
            detail(R.string.schedule_field_week, R.string.schedule_physics_week, course.week),
            weekdays.getOrNull(course.day)?.let { detail(R.string.schedule_field_weekday, it) },
            detail(R.string.schedule_field_hours, R.string.schedule_physics_hours, course.hours),
        ),
    )
}

internal fun examEvents(exams: List<ExamRecord>): List<ScheduleEvent> = exams.mapNotNull { exam ->
    if (exam.endsAtMillis <= exam.startsAtMillis) return@mapNotNull null
    ScheduleEvent(
        id = stableId("exam", exam.courseId, exam.session, exam.startsAtMillis, exam.endsAtMillis, exam.examRoom),
        kind = ScheduleEventKind.Exam,
        start = Instant.ofEpochMilli(exam.startsAtMillis),
        end = Instant.ofEpochMilli(exam.endsAtMillis),
        title = ScheduleText.Resource(R.string.schedule_exam_title, listOf(exam.courseName)),
        subtitle = exam.teacher.ifEmpty { null },
        location = exam.examRoom.ifEmpty { null },
        details = listOfNotNull(
            detail(R.string.schedule_field_campus, exam.campus), detail(R.string.schedule_field_session, exam.session),
            detail(R.string.schedule_field_exam_time, exam.examTime), detail(R.string.schedule_field_seat, exam.seatNumber),
            detail(R.string.schedule_field_ticket, exam.admissionTicketNumber), detail(R.string.schedule_field_remarks, exam.remarks),
        ),
    )
}

internal fun assignmentEvents(groups: List<AssignmentGroup>): List<ScheduleEvent> = groups.flatMap { group ->
    group.assignments.filter { it.canSubmit && !it.submitted }.map { assignment ->
        ScheduleEvent(
            id = stableId("assignment", group.course.id, assignment.id),
            kind = ScheduleEventKind.Assignment,
            start = Instant.ofEpochMilli(assignment.deadline),
            title = ScheduleText.Literal(assignment.title),
            subtitle = group.course.name.ifEmpty { null },
            details = listOfNotNull(
                detail(R.string.schedule_field_publisher, assignment.publisher),
                ScheduleEventDetail(R.string.schedule_field_submission_start, ScheduleText.DateTime(Instant.ofEpochMilli(assignment.start))),
                detail(R.string.schedule_field_status, R.string.schedule_pending_submission),
            ),
        )
    }
}

internal fun chaoxingEvents(assignments: List<ChaoxingAssignment>): List<ScheduleEvent> = assignments.mapNotNull { assignment ->
    val deadline = assignment.deadline ?: return@mapNotNull null
    ScheduleEvent(
        id = stableId("chaoxingAssignment", assignment.detailUrl),
        kind = ScheduleEventKind.ChaoxingAssignment,
        start = deadline,
        title = ScheduleText.Literal(assignment.title),
        subtitle = assignment.courseName.ifEmpty { null },
        details = listOfNotNull(detail(R.string.schedule_field_status, assignment.status.displayName())),
    )
}

internal fun electricityEvents(dorms: List<Dorm>, readings: List<Reading>): List<ScheduleEvent> {
    val dorm = dorms.filter { it.favorite }.minByOrNull { it.id } ?: dorms.minByOrNull { it.id } ?: return emptyList()
    val records = readings.filter { it.dormId == dorm.id }
    val prediction = predictExhaustionDate(records.map { ElectricityRecord(Instant.ofEpochMilli(it.time), it.electricity) })
        ?: return emptyList()
    val campus = Campus.entries.firstOrNull { it.name == dorm.campus }?.displayName() ?: dorm.campus
    val name = listOf(campus, dorm.building, dorm.room).filter { it.isNotEmpty() }.joinToString(" · ")
    val electricity = dorm.electricity ?: records.lastOrNull()?.electricity
    val lastUpdate = dorm.updatedAt ?: records.lastOrNull()?.time
    return listOf(ScheduleEvent(
        id = stableId("electricity", dorm.id),
        kind = ScheduleEventKind.Electricity,
        start = prediction,
        title = ScheduleText.Resource(R.string.schedule_electricity_title),
        subtitle = name.ifEmpty { null },
        details = listOfNotNull(
            electricity?.let { detail(R.string.schedule_field_electricity, R.string.schedule_electricity_value, it) },
            lastUpdate?.let { ScheduleEventDetail(R.string.schedule_field_last_update, ScheduleText.DateTime(Instant.ofEpochMilli(it))) },
        ),
    ))
}

internal fun customScheduleEvents(events: List<CustomScheduleEvent>): List<ScheduleEvent> = events.map { event ->
    ScheduleEvent(
        id = event.id,
        kind = ScheduleEventKind.Custom,
        start = event.start,
        end = event.end,
        title = ScheduleText.Literal(event.title),
        location = event.location,
        details = listOfNotNull(detail(R.string.schedule_field_remarks, event.notes)),
    )
}

internal fun mergeScheduleEvents(vararg sources: List<ScheduleEvent>): List<ScheduleEvent> = sources.asSequence()
    .flatten().associateBy { it.id }.values.sortedWith(compareBy<ScheduleEvent> { it.start }.thenBy { it.kind.ordinal }.thenBy { it.id })

private fun stableId(vararg values: Any): String = values.joinToString("|") { value ->
    val text = value.toString()
    "${text.length}:$text"
}

private fun detail(@StringRes label: Int, value: String?): ScheduleEventDetail? =
    value?.takeIf { it.isNotEmpty() }?.let { ScheduleEventDetail(label, ScheduleText.Literal(it)) }

private fun detail(@StringRes label: Int, @StringRes value: Int, vararg arguments: Any): ScheduleEventDetail =
    ScheduleEventDetail(label, ScheduleText.Resource(value, arguments.toList()))
