package com.zhelearn.csustplanet.ui.features.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustkit.SemesterStatus
import com.zhelearn.csustkit.coursesOn
import com.zhelearn.csustkit.semesterStatus
import com.zhelearn.csustkit.unfinishedCourses
import com.zhelearn.csustplanet.data.schedule.CourseScheduleRepository
import com.zhelearn.csustplanet.data.schedule.ScheduledOccurrence
import com.zhelearn.csustplanet.data.schedule.ActiveCourseSchedule
import com.zhelearn.csustplanet.data.schedule.occurrence
import com.zhelearn.csustplanet.data.schedule.schoolSectionTimes
import com.zhelearn.csustplanet.data.schedule.schoolZone
import com.zhelearn.csustplanet.data.schedule.toCalendarDate
import com.zhelearn.csustplanet.data.schedule.toRustCourses
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlin.time.Duration.Companion.milliseconds

internal data class OverviewCourse(val occurrence: ScheduledOccurrence, val isCurrent: Boolean)
internal sealed interface CourseDisplay {
    data object Empty : CourseDisplay
    data class BeforeSemester(val days: Long) : CourseDisplay
    data object AfterSemester : CourseDisplay
    data class Today(val courses: List<OverviewCourse>) : CourseDisplay
    data class Tomorrow(val hadCoursesToday: Boolean, val courses: List<OverviewCourse>) : CourseDisplay
}
internal data class OverviewState(
    val activeSchedule: ActiveCourseSchedule? = null,
    val date: LocalDate = LocalDate.now(schoolZone),
    val week: Long? = null,
    val display: CourseDisplay = CourseDisplay.Empty,
)

internal class OverviewViewModel(repository: CourseScheduleRepository) : ViewModel() {
    private val clock = flow {
        while (true) {
            emit(Instant.now())
            delay(60_000.milliseconds)
        }
    }
    val state = combine(repository.activeCourseSchedule, clock) { active, now ->
        val today = now.atZone(schoolZone).toLocalDate()
        val schedule = active.data
        if (schedule == null) OverviewState(activeSchedule = active, date = today)
        else {
            val start = LocalDate.parse(schedule.startDate).toCalendarDate()
            val weekCount = schedule.resolvedWeekCount.toLong()
            val status = semesterStatus(start, today.toCalendarDate(), weekCount)
            val display = when (status) {
                is SemesterStatus.BeforeSemester -> CourseDisplay.BeforeSemester(status.daysUntilStart)
                is SemesterStatus.AfterSemester -> CourseDisplay.AfterSemester
                is SemesterStatus.InSemester -> {
                    val courses = schedule.toRustCourses()
                    val unfinished = unfinishedCourses(now, start, courses, weekCount)
                    if (unfinished.isNotEmpty()) {
                        CourseDisplay.Today(unfinished.map { OverviewCourse(schedule.occurrence(it.occurrence), it.isCurrent) })
                    } else {
                        val todayCourses = coursesOn(today.toCalendarDate(), start, courses, weekCount)
                        val times = schoolSectionTimes()
                        val tomorrow = coursesOn(today.plusDays(1).toCalendarDate(), start, courses, weekCount)
                            .map { schedule.occurrence(it) }
                            .filter { it.session.start >= 1 && it.session.end >= it.session.start && it.session.end <= times.size }
                            .map { OverviewCourse(it, false) }
                        CourseDisplay.Tomorrow(todayCourses.isNotEmpty(), tomorrow)
                    }
                }
            }
            OverviewState(active, today, (status as? SemesterStatus.InSemester)?.week, display)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OverviewState())
}
