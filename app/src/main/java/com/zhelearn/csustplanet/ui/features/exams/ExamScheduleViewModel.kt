package com.zhelearn.csustplanet.ui.features.exams

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustkit.ExamScheduleQuery
import com.zhelearn.csustkit.SemesterType
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.exams.ExamRecord
import com.zhelearn.csustplanet.data.exams.ExamScheduleRepository
import com.zhelearn.csustplanet.ui.features.educationErrorMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException

internal data class ExamScheduleUiState(
    val exams: List<ExamRecord>? = null,
    val cachedAt: Long? = null,
    val availableSemesters: List<String> = emptyList(),
    val selectedSemester: String? = null,
    val selectedType: SemesterType? = null,
    val isLoadingExams: Boolean = false,
    val isLoadingSemesters: Boolean = false,
    @get:StringRes val errorRes: Int? = null,
)

internal class ExamScheduleViewModel(
    private val repository: ExamScheduleRepository,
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
            } catch (error: IOException) {
                _uiState.update { it.copy(errorRes = R.string.exam_schedule_query_error) }
            } catch (error: Exception) {
                val message = error.educationErrorMessage(
                    R.string.exam_schedule_query_error,
                    R.string.exam_schedule_sign_in_required,
                )
                _uiState.update { it.copy(errorRes = message) }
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
            } catch (error: Exception) {
                val message = error.educationErrorMessage(
                    R.string.exam_schedule_semesters_error,
                    R.string.exam_schedule_sign_in_required,
                )
                _uiState.update { it.copy(errorRes = message) }
            } finally {
                _uiState.update { it.copy(isLoadingSemesters = false) }
            }
        }
    }

    fun selectSemester(semester: String?) = _uiState.update { it.copy(selectedSemester = semester) }

    fun selectType(type: SemesterType?) = _uiState.update { it.copy(selectedType = type) }

    fun clearError() = _uiState.update { it.copy(errorRes = null) }
}
