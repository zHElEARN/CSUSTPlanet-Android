package com.zhelearn.csustplanet.ui.features.grades

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustplanet.R
import com.zhelearn.csustkit.gradeStatistics
import com.zhelearn.csustplanet.data.grades.GradeRecord
import com.zhelearn.csustplanet.data.grades.GradeRepository
import com.zhelearn.csustplanet.data.grades.toRustGrades
import com.zhelearn.csustplanet.ui.features.educationErrorMessage
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal data class SemesterGrades(
    val semester: String,
    val grades: List<GradeRecord>,
    val gpa: Double,
    val averageGrade: Double,
)

internal data class GradeStatistics(
    val gpa: Double,
    val averageGrade: Double,
    val weightedAverageGrade: Double,
    val totalCredits: Double,
    val totalCourses: Int,
)

internal data class GradeResults(
    val statistics: GradeStatistics,
    val semesters: List<SemesterGrades>,
    val totalHours: Double?,
    val gradePointDistribution: List<GradePointBucket>,
)

internal data class GradePointBucket(val gradePoint: Double, val courseCount: Int)

internal data class GradesUiState(
    val results: GradeResults? = null,
    val cachedAt: Long? = null,
    val isLoading: Boolean = false,
    val searchText: String = "",
    val isSelectionMode: Boolean = false,
    val selectedCourseIds: Set<String> = emptySet(),
    @get:StringRes val errorRes: Int? = null,
    val isExporting: Boolean = false,
    @get:StringRes val exportMessageRes: Int? = null,
) {
    val filteredSemesters: List<SemesterGrades>
        get() = results?.semesters.orEmpty().mapNotNull { semester ->
            val grades = semester.grades.filter { it.courseName.contains(searchText, ignoreCase = true) }
            semester.copy(grades = grades).takeIf { grades.isNotEmpty() }
        }

    val displayedStatistics: GradeStatistics?
        get() = if (isSelectionMode) {
            results?.semesters?.flatMap { it.grades }
                ?.filter { it.courseId in selectedCourseIds }?.statistics()
        } else results?.statistics
}

internal class GradesViewModel(
    private val repository: GradeRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GradesUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.cachedGrades.collect { cached ->
                val results = cached?.value?.toResults()
                _uiState.update {
                    it.copy(results = results, cachedAt = cached?.cachedAt, isSelectionMode = false, selectedCourseIds = emptySet())
                }
            }
        }
        refresh()
    }

    fun refresh() {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, errorRes = null) }
        viewModelScope.launch {
            try {
                repository.refreshGrades()
                cancelSelection()
            } catch (error: CancellationException) {
                throw error
            } catch (_: IOException) {
                _uiState.update { it.copy(errorRes = R.string.grades_query_error) }
            } catch (error: Exception) {
                val message = error.educationErrorMessage(
                    R.string.grades_query_error,
                    R.string.grades_sign_in_required,
                )
                _uiState.update { it.copy(errorRes = message) }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun exportGrades(destination: Uri) {
        if (_uiState.value.isExporting) return
        _uiState.update { it.copy(isExporting = true, exportMessageRes = null) }
        viewModelScope.launch {
            val message = try {
                if (repository.exportGrades(destination)) {
                    R.string.grades_export_success
                } else {
                    R.string.grades_export_empty
                }
            } catch (_: IOException) {
                R.string.grades_export_error
            } catch (_: SecurityException) {
                R.string.grades_export_error
            }
            _uiState.update { it.copy(isExporting = false, exportMessageRes = message) }
        }
    }

    fun clearExportMessage() = _uiState.update { it.copy(exportMessageRes = null) }

    fun clearError() = _uiState.update { it.copy(errorRes = null) }

    fun setSearchText(text: String) = _uiState.update { it.copy(searchText = text) }

    fun startSelection() = _uiState.update { state ->
        state.copy(isSelectionMode = true, selectedCourseIds = state.filteredCourseIds())
    }

    fun cancelSelection() = _uiState.update { it.copy(isSelectionMode = false, selectedCourseIds = emptySet()) }

    fun selectAll() = _uiState.update { it.copy(selectedCourseIds = it.filteredCourseIds()) }

    fun clearSelection() = _uiState.update { it.copy(selectedCourseIds = emptySet()) }

    fun toggleSelection(courseId: String) = _uiState.update { state ->
        val selected = state.selectedCourseIds
        state.copy(selectedCourseIds = if (courseId in selected) selected - courseId else selected + courseId)
    }
}

private fun GradesUiState.filteredCourseIds(): Set<String> =
    filteredSemesters.flatMap { it.grades }.mapTo(mutableSetOf()) { it.courseId }

private fun List<GradeRecord>.toResults(): GradeResults {
    val rustStatistics = gradeStatistics(toRustGrades())
    val summaries = rustStatistics.semesters.associateBy { it.semester }
    val semesters = groupBy { it.semester }.toSortedMap(reverseOrder()).map { (semester, grades) ->
        val summary = summaries.getValue(semester)
        SemesterGrades(semester, grades, gpa = summary.gpa, averageGrade = summary.averageGrade)
    }
    val distribution = rustStatistics.gradePointDistribution.map {
        GradePointBucket(gradePoint = it.gradePoint, courseCount = it.count.toInt())
    }
    return GradeResults(
        statistics = rustStatistics.toUiStatistics(),
        semesters = semesters,
        totalHours = rustStatistics.totalHours,
        gradePointDistribution = distribution,
    )
}

private fun List<GradeRecord>.statistics(): GradeStatistics = gradeStatistics(toRustGrades()).toUiStatistics()

private fun com.zhelearn.csustkit.GradeStatistics.toUiStatistics() = GradeStatistics(
    gpa = gpa,
    averageGrade = averageGrade,
    weightedAverageGrade = weightedAverageGrade,
    totalCredits = totalCredits,
    totalCourses = totalCourses.toInt(),
)
