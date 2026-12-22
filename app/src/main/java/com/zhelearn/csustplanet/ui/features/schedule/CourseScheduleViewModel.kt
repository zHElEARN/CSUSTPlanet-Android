package com.zhelearn.csustplanet.ui.features.schedule

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.calendar.SystemCalendarException
import com.zhelearn.csustplanet.data.calendar.SystemCalendarExporter
import com.zhelearn.csustplanet.data.calendar.SystemCalendarIssue
import com.zhelearn.csustplanet.data.schedule.ActiveCourseSchedule
import com.zhelearn.csustplanet.data.schedule.CourseScheduleDisplaySettings
import com.zhelearn.csustplanet.data.schedule.CourseScheduleRepository
import com.zhelearn.csustplanet.data.schedule.CourseScheduleData
import com.zhelearn.csustplanet.data.schedule.ScheduleCalculations
import com.zhelearn.csustplanet.data.schedule.ScheduledOccurrence
import com.zhelearn.csustplanet.data.schedule.calculateSchedule
import com.zhelearn.csustplanet.data.schedule.exportCourseSchedule
import com.zhelearn.csustplanet.data.schedule.schoolWeekCount
import com.zhelearn.csustplanet.data.schedule.schoolSectionTimes
import com.zhelearn.csustplanet.data.schedule.schoolZone
import com.zhelearn.csustkit.SectionTime
import com.zhelearn.csustplanet.ui.components.ErrorMessage
import com.zhelearn.csustplanet.ui.components.toErrorMessage
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException

internal data class ScheduleState(val weekCount: Int, val sectionTimes: List<SectionTime>,
    val schedule: CourseScheduleData? = null, val calculations: ScheduleCalculations? = null, val week: Int = 1, val currentWeek: Int? = null,
    val cachedAt: Long? = null,
    val ready: Boolean = false, val customScheduleId: String? = null, val scheduleName: String? = null,
    val customCourseIds: List<String> = emptyList(),
    val loading: Boolean = false, val semestersLoading: Boolean = false, val semesters: List<String> = emptyList(),
    val semesterChoice: String? = null, val selectedSemester: String? = null, val error: ErrorMessage? = null,
    @param:StringRes val noticeRes: Int? = null,
    val calendarExportSheetVisible: Boolean = false,
    val exportingCalendar: Boolean = false,
    val selectedOccurrence: ScheduledOccurrence? = null,
    val displaySettings: CourseScheduleDisplaySettings = CourseScheduleDisplaySettings.Default) {
    val isCustom: Boolean get() = customScheduleId != null
    fun customCourseIdFor(occurrence: ScheduledOccurrence): String? =
        customCourseIds.getOrNull(occurrence.courseIndex)
}
internal class CourseScheduleViewModel(
    private val repository: CourseScheduleRepository,
    private val calendarExporter: SystemCalendarExporter,
) : ViewModel() {
    private val mutable = MutableStateFlow(ScheduleState(weekCount = schoolWeekCount(), sectionTimes = schoolSectionTimes()))
    val state = mutable.asStateFlow()
    private var semestersJob: Job? = null
    private var semestersGeneration = 0
    init {
        viewModelScope.launch {
            repository.activeCourseSchedule.collect { active ->
                val first = !mutable.value.ready
                applySchedule(active)
                if (first && !active.isCustom) refresh(null)
            }
        }
        viewModelScope.launch {
            repository.displaySettings.settings.collect { displaySettings ->
                mutable.update { it.copy(displaySettings = displaySettings) }
            }
        }
    }

    private fun applySchedule(active: ActiveCourseSchedule) {
        val schedule = active.data
        val weekCount = schedule?.resolvedWeekCount ?: schoolWeekCount()
        val calculations = schedule?.let { calculateSchedule(it, LocalDate.now(schoolZone)) }
        val currentWeek = calculations?.currentWeek
        mutable.update {
            val sameSchedule = it.ready &&
                it.customScheduleId == active.customId &&
                it.schedule?.startDate == schedule?.startDate &&
                it.schedule?.semester == schedule?.semester
            it.copy(
                ready = true,
                customScheduleId = active.customId,
                scheduleName = active.name,
                customCourseIds = active.customCourseIds,
                schedule = schedule,
                calculations = calculations,
                weekCount = weekCount,
                currentWeek = currentWeek,
                week = if (sameSchedule) it.week.coerceIn(1, weekCount) else (currentWeek ?: it.week.coerceIn(1, weekCount)),
                selectedSemester = schedule?.semester,
                cachedAt = active.cachedAt,
                calendarExportSheetVisible = if (active.isCustom) false else it.calendarExportSheetVisible,
                selectedOccurrence = if (it.customScheduleId == active.customId && it.schedule == schedule) {
                    it.selectedOccurrence
                } else {
                    null
                },
            )
        }
    }

    fun refresh(semester: String? = mutable.value.selectedSemester) {
        if (!mutable.value.ready || mutable.value.isCustom || mutable.value.loading) return
        mutable.update { it.copy(loading = true) }
        viewModelScope.launch {
            try { repository.refresh(semester) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.update { it.copy(error = e.toErrorMessage(R.string.course_schedule_error)) } }
            finally { mutable.update { it.copy(loading = false) } }
        }
    }
    fun openSemesters() {
        semestersGeneration++
        semestersJob?.cancel()
        mutable.update { it.copy(semesters = emptyList(), semesterChoice = null, semestersLoading = false) }
        loadSemesters()
    }
    fun loadSemesters() {
        if (mutable.value.isCustom || mutable.value.semestersLoading) return
        mutable.update { it.copy(semestersLoading = true) }
        val generation = semestersGeneration
        semestersJob = viewModelScope.launch {
            try { val options = repository.semesters(); if (generation == semestersGeneration) mutable.update { it.copy(semesters = options.semesters, semesterChoice = options.defaultSemester) } }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { if (generation == semestersGeneration) mutable.update { it.copy(error = e.toErrorMessage(R.string.course_schedule_semesters_error)) } }
            finally { if (generation == semestersGeneration) mutable.update { it.copy(semestersLoading = false) } }
        }
    }
    fun chooseSemester(value: String?) { mutable.update { it.copy(semesterChoice = value) } }
    fun week(value: Int) { mutable.update { it.copy(week = value.coerceIn(1, it.weekCount)) } }

    fun selectOccurrence(occurrence: ScheduledOccurrence?) {
        mutable.update { state ->
            if (occurrence == null || state.schedule?.courses?.contains(occurrence.course) == true) {
                state.copy(selectedOccurrence = occurrence)
            } else {
                state
            }
        }
    }

    fun openCalendarExportSheet() {
        val current = mutable.value
        if (!current.ready || current.isCustom || current.loading) return
        mutable.update { it.copy(calendarExportSheetVisible = true) }
    }

    fun dismissCalendarExportSheet() {
        if (mutable.value.exportingCalendar) return
        mutable.update { it.copy(calendarExportSheetVisible = false) }
    }

    fun exportToCalendar(reminderMinutes: List<Int>) {
        val current = mutable.value
        if (current.isCustom || current.exportingCalendar) return
        val schedule = current.schedule
        if (schedule == null) {
            mutable.update { it.copy(error = ErrorMessage(null, R.string.course_schedule_calendar_no_events)) }
            return
        }
        mutable.update { it.copy(exportingCalendar = true, error = null) }
        viewModelScope.launch {
            try {
                calendarExporter.exportCourseSchedule(schedule, reminderMinutes)
                mutable.update {
                    it.copy(
                        calendarExportSheetVisible = false,
                        noticeRes = R.string.course_schedule_calendar_export_success,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SystemCalendarException) {
                val fallbackRes = when (e.issue) {
                    SystemCalendarIssue.PermissionDenied -> R.string.course_schedule_calendar_permission_denied_message
                    SystemCalendarIssue.CalendarCreationFailed -> R.string.course_schedule_calendar_create_failed
                    SystemCalendarIssue.WriteFailed -> R.string.course_schedule_calendar_export_failed
                }
                mutable.update { it.copy(error = ErrorMessage(null, fallbackRes)) }
            } catch (e: Exception) {
                mutable.update { it.copy(error = e.toErrorMessage(R.string.course_schedule_calendar_export_failed)) }
            } finally {
                mutable.update { it.copy(exportingCalendar = false) }
            }
        }
    }

    fun clearError() { mutable.update { it.copy(error = null) } }
    fun clearNotice() { mutable.update { it.copy(noticeRes = null) } }
}
