package com.zhelearn.csustplanet.ui.features.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.schedule.CourseScheduleRepository
import com.zhelearn.csustplanet.data.schedule.SchoolSchedule
import com.zhelearn.csustplanet.data.schedule.ScheduleCalculations
import com.zhelearn.csustplanet.data.schedule.calculateSchedule
import com.zhelearn.csustplanet.data.schedule.schoolWeekCount
import com.zhelearn.csustplanet.data.schedule.schoolSectionTimes
import com.zhelearn.csustplanet.data.schedule.schoolZone
import com.zhelearn.csustkit.SectionTime
import com.zhelearn.csustplanet.ui.features.educationErrorMessage
import java.time.LocalDate
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException

internal data class ScheduleState(val weekCount: Int, val sectionTimes: List<SectionTime>,
    val schedule: SchoolSchedule? = null, val calculations: ScheduleCalculations? = null, val week: Int = 1, val currentWeek: Int? = null,
    val cachedAt: Long? = null,
    val loading: Boolean = false, val semestersLoading: Boolean = false, val semesters: List<String> = emptyList(),
    val semesterChoice: String? = null, val selectedSemester: String? = null, val error: Int? = null)
internal class CourseScheduleViewModel(private val repository: CourseScheduleRepository) : ViewModel() {
    private val mutable = MutableStateFlow(ScheduleState(weekCount = schoolWeekCount(), sectionTimes = schoolSectionTimes()))
    val state = mutable.asStateFlow()
    private var semestersJob: Job? = null
    private var semestersGeneration = 0
    init {
        viewModelScope.launch {
            repository.cachedSchedule.collect { cached ->
                val schedule = cached?.value
                if (schedule == null) mutable.update { it.copy(schedule = null, calculations = null, currentWeek = null, cachedAt = null) }
                else applySchedule(schedule, cached.cachedAt)
            }
        }
        refresh(null)
    }
    private fun applySchedule(schedule: SchoolSchedule, cachedAt: Long) {
        val calculations = calculateSchedule(schedule, LocalDate.now(schoolZone), mutable.value.weekCount)
        val week = calculations.currentWeek
        mutable.update { it.copy(schedule = schedule, calculations = calculations, currentWeek = week, week = week ?: it.week,
            selectedSemester = schedule.semester, cachedAt = cachedAt) }
    }
    fun refresh(semester: String? = mutable.value.selectedSemester) {
        if (mutable.value.loading) return
        mutable.update { it.copy(loading = true) }
        viewModelScope.launch {
            try { repository.refresh(semester) }
            catch (e: CancellationException) { throw e }
            catch (e: IOException) { mutable.update { it.copy(error = R.string.course_schedule_error) } }
            catch (e: Exception) { mutable.update { it.copy(error = e.educationErrorMessage(R.string.course_schedule_error, R.string.exam_schedule_sign_in_required)) } }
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
        if (mutable.value.semestersLoading) return
        mutable.update { it.copy(semestersLoading = true) }
        val generation = semestersGeneration
        semestersJob = viewModelScope.launch {
            try { val options = repository.semesters(); if (generation == semestersGeneration) mutable.update { it.copy(semesters = options.semesters, semesterChoice = options.defaultSemester) } }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { if (generation == semestersGeneration) mutable.update { it.copy(error = e.educationErrorMessage(R.string.course_schedule_semesters_error, R.string.exam_schedule_sign_in_required)) } }
            finally { if (generation == semestersGeneration) mutable.update { it.copy(semestersLoading = false) } }
        }
    }
    fun chooseSemester(value: String?) { mutable.update { it.copy(semesterChoice = value) } }
    fun week(value: Int) { mutable.update { it.copy(week = value.coerceIn(1, it.weekCount)) } }
    fun clearError() { mutable.update { it.copy(error = null) } }
}
