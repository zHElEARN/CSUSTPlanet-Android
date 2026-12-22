package com.zhelearn.csustplanet.ui.features.exams

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustkit.ExamScheduleQuery
import com.zhelearn.csustkit.SemesterType
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.calendar.SystemCalendarException
import com.zhelearn.csustplanet.data.calendar.SystemCalendarExporter
import com.zhelearn.csustplanet.data.calendar.errorMessageRes
import com.zhelearn.csustplanet.data.exams.ExamRecord
import com.zhelearn.csustplanet.data.exams.ExamScheduleRepository
import com.zhelearn.csustplanet.data.exams.exportExamSchedule
import com.zhelearn.csustplanet.ui.components.ErrorMessage
import com.zhelearn.csustplanet.ui.components.toErrorMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal data class ExamScheduleUiState(
    val exams: List<ExamRecord>? = null,
    val cachedAt: Long? = null,
    val availableSemesters: List<String> = emptyList(),
    val selectedSemester: String? = null,
    val selectedType: SemesterType? = null,
    val isLoadingExams: Boolean = false,
    val isLoadingSemesters: Boolean = false,
    val isExportingCalendar: Boolean = false,
    val error: ErrorMessage? = null,
    @param:StringRes val noticeRes: Int? = null,
)

internal class ExamScheduleViewModel(
    private val repository: ExamScheduleRepository,
    private val calendarExporter: SystemCalendarExporter,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ExamScheduleUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.cachedExams.collect { cached -> _uiState.update { it.copy(exams = cached?.value, cachedAt = cached?.cachedAt) } }
        }
        refreshExams()
        refreshSemesters()
    }

    fun refreshExams() {
        val state = _uiState.value
        if (state.isLoadingExams) return
        val query = ExamScheduleQuery(state.selectedSemester, state.selectedType)
        _uiState.update { it.copy(isLoadingExams = true) }
        viewModelScope.launch {
            try {
                repository.refreshExams(query)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update { it.copy(error = error.toErrorMessage(R.string.exam_schedule_query_error)) }
            } finally {
                _uiState.update { it.copy(isLoadingExams = false) }
            }
        }
    }

    fun refreshSemesters() {
        if (_uiState.value.isLoadingSemesters) return
        _uiState.update { it.copy(isLoadingSemesters = true) }
        viewModelScope.launch {
            try {
                val options = repository.getAvailableSemesters()
                _uiState.update {
                    it.copy(
                        availableSemesters = options.semesters,
                        selectedSemester = options.defaultSemester,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update { it.copy(error = error.toErrorMessage(R.string.exam_schedule_semesters_error)) }
            } finally {
                _uiState.update { it.copy(isLoadingSemesters = false) }
            }
        }
    }

    fun selectSemester(semester: String?) = _uiState.update { it.copy(selectedSemester = semester) }

    fun selectType(type: SemesterType?) = _uiState.update { it.copy(selectedType = type) }

    fun exportToCalendar() {
        val state = _uiState.value
        if (state.isLoadingExams || state.isExportingCalendar) return
        val exams = state.exams.orEmpty()
        if (exams.isEmpty()) {
            _uiState.update { it.copy(error = ErrorMessage(null, R.string.exam_schedule_calendar_no_events)) }
            return
        }
        _uiState.update { it.copy(isExportingCalendar = true, error = null) }
        viewModelScope.launch {
            try {
                calendarExporter.exportExamSchedule(exams)
                _uiState.update { it.copy(noticeRes = R.string.exam_schedule_calendar_export_success) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: SystemCalendarException) {
                _uiState.update { it.copy(error = ErrorMessage(null, error.issue.errorMessageRes())) }
            } catch (error: Exception) {
                _uiState.update { it.copy(error = error.toErrorMessage(R.string.course_schedule_calendar_export_failed)) }
            } finally {
                _uiState.update { it.copy(isExportingCalendar = false) }
            }
        }
    }

    fun clearError() = _uiState.update { it.copy(error = null) }

    fun clearNotice() = _uiState.update { it.copy(noticeRes = null) }
}
