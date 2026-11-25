package com.zhelearn.csustplanet.ui.features.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.schedule.CourseScheduleRepository
import com.zhelearn.csustplanet.data.schedule.SchoolSchedule
import com.zhelearn.csustplanet.ui.features.educationErrorMessage
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException

internal data class ScheduleState(val schedule: SchoolSchedule? = null, val week: Int = 1, val currentWeek: Int? = null,
    val loading: Boolean = false, val semestersLoading: Boolean = false, val semesters: List<String> = emptyList(),
    val semesterChoice: String? = null, val selectedSemester: String? = null, val error: Int? = null)
internal class CourseScheduleViewModel(private val repository: CourseScheduleRepository) : ViewModel() {
    private val mutable = MutableStateFlow(ScheduleState())
    val state = mutable.asStateFlow()
    private var semestersJob: Job? = null
    private var semestersGeneration = 0
    private val cacheJob = viewModelScope.launch { repository.cached()?.let(::applySchedule) }
    init { refresh(null) }
    private fun applySchedule(schedule: SchoolSchedule) {
        val days = ChronoUnit.DAYS.between(LocalDate.parse(schedule.startDate), LocalDate.now(ZoneId.of("Asia/Shanghai")))
        val week = if (days in 0 until 140) (days / 7 + 1).toInt() else null
        mutable.update { it.copy(schedule = schedule, currentWeek = week, week = week ?: it.week) }
    }
    fun refresh(semester: String? = mutable.value.selectedSemester) {
        if (mutable.value.loading) return
        mutable.update { it.copy(loading = true) }
        viewModelScope.launch {
            try { cacheJob.join(); applySchedule(repository.refresh(semester)); mutable.update { it.copy(selectedSemester = semester) } }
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
    fun week(value: Int) { mutable.update { it.copy(week = value.coerceIn(1, 20)) } }
    fun clearError() { mutable.update { it.copy(error = null) } }
}
