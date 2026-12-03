package com.zhelearn.csustplanet.data.schedule

import com.zhelearn.csustplanet.data.cache.Cached
import java.time.LocalDate

internal data class CustomCourseSchedule(
    val id: String,
    val name: String,
    val startDate: String,
    val weekCount: Int,
    val remarks: String,
    val createdAt: Long,
    val courses: List<CustomCourse>,
) {
    fun toScheduleData() = CourseScheduleData(
        semester = null,
        startDate = startDate,
        courses = courses.map { course ->
            ScheduleCourse(course.name, course.teacher, course.group, course.sessions.map { it.value })
        },
        remarks = listOf(remarks).filter(String::isNotEmpty),
        weekCount = weekCount,
    )
}

internal data class CustomCourse(
    val id: String,
    val name: String,
    val teacher: String?,
    val group: String?,
    val sessions: List<CustomSession>,
)

internal data class CustomSession(val id: String, val value: ScheduleSession)

internal data class CustomScheduleInfo(val name: String, val startDate: LocalDate, val weekCount: Int, val remarks: String)

internal data class CourseScheduleSettings(
    val school: Cached<CourseScheduleData>?,
    val custom: List<CustomCourseSchedule>,
    val currentScheduleId: String?,
    val customReadFailed: Boolean,
)

internal data class ActiveCourseSchedule(
    val customId: String?,
    val name: String?,
    val data: CourseScheduleData?,
    val cachedAt: Long? = null,
    val customCourseIds: List<String> = emptyList(),
) {
    val isCustom: Boolean get() = customId != null
}

internal enum class CustomScheduleIssue {
    BlankName,
    NotSunday,
    SectionRange,
    EmptyWeeks,
    DuplicateCourse,
    DuplicateSession,
    NoSchool,
    Active,
    Missing,
}

internal class CustomScheduleException(val issue: CustomScheduleIssue) : Exception()
