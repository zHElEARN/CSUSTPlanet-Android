package com.zhelearn.csustplanet.data.schedule

import com.zhelearn.csustkit.CalendarDate
import com.zhelearn.csustkit.DayOfWeek
import com.zhelearn.csustkit.EduCourse
import com.zhelearn.csustkit.ScheduleSession as RustSession
import com.zhelearn.csustkit.SemesterStatus
import com.zhelearn.csustkit.datesOfWeek
import com.zhelearn.csustkit.defaultWeekCount
import com.zhelearn.csustkit.sectionTimes
import com.zhelearn.csustkit.semesterStatus
import com.zhelearn.csustkit.weeklyCourses
import java.time.LocalDate
import java.time.ZoneId

internal data class ScheduledOccurrence(
    val course: ScheduleCourse,
    val session: ScheduleSession,
    val courseIndex: Int = -1,
)

internal data class ScheduleCalculations(
    val currentWeek: Int?,
    val datesByWeek: List<List<LocalDate>>,
    val coursesByWeek: Map<Int, List<ScheduledOccurrence>>,
)

internal val schoolZone: ZoneId = ZoneId.of("Asia/Shanghai")
internal fun LocalDate.toCalendarDate() = CalendarDate(year, monthValue.toUInt(), dayOfMonth.toUInt())
internal fun CalendarDate.toLocalDate(): LocalDate = LocalDate.of(year, month.toInt(), day.toInt())

internal fun calculateSchedule(schedule: CourseScheduleData, today: LocalDate): ScheduleCalculations {
    val weekCount = schedule.resolvedWeekCount
    val start = LocalDate.parse(schedule.startDate).toCalendarDate()
    val status = semesterStatus(start, today.toCalendarDate(), weekCount.toLong())
    val courses = schedule.toRustCourses()
    val weekly = weeklyCourses(courses).mapKeys { it.key.toInt() }.mapValues { (_, occurrences) ->
        occurrences.map { occurrence -> schedule.occurrence(occurrence) }
    }
    return ScheduleCalculations(
        currentWeek = (status as? SemesterStatus.InSemester)?.week?.toInt(),
        datesByWeek = (1..weekCount).map { week -> datesOfWeek(week.toLong(), start).map { it.toLocalDate() } },
        coursesByWeek = weekly,
    )
}

internal fun CourseScheduleData.toRustCourses(): List<EduCourse> = courses.map { course ->
        EduCourse(course.name, course.group, course.teacher, course.sessions.map { session ->
            val day = when (session.day) {
                1 -> DayOfWeek.MONDAY
                2 -> DayOfWeek.TUESDAY
                3 -> DayOfWeek.WEDNESDAY
                4 -> DayOfWeek.THURSDAY
                5 -> DayOfWeek.FRIDAY
                6 -> DayOfWeek.SATURDAY
                7 -> DayOfWeek.SUNDAY
                else -> error("Invalid weekday in cached course schedule")
            }
            RustSession(session.weeks.map(Int::toLong), session.start.toLong(), session.end.toLong(), day, session.classroom)
        })
    }
internal fun CourseScheduleData.occurrence(index: com.zhelearn.csustkit.CourseOccurrence): ScheduledOccurrence {
    val courseIndex = index.courseIndex.toInt()
    val course = courses[courseIndex]
    return ScheduledOccurrence(course, course.sessions[index.sessionIndex.toInt()], courseIndex)
}

internal fun schoolWeekCount(): Int = defaultWeekCount().toInt()
internal fun schoolSectionTimes() = sectionTimes()
