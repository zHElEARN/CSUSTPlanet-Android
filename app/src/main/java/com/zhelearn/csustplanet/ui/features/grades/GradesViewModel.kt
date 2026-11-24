package com.zhelearn.csustplanet.ui.features.grades

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustkit.EduException
import com.zhelearn.csustkit.SessionInitException
import com.zhelearn.csustkit.SsoException
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.auth.EducationSignInRequired
import com.zhelearn.csustplanet.data.auth.ReloginCaptchaRequester
import com.zhelearn.csustplanet.data.auth.SessionStorageException
import com.zhelearn.csustplanet.data.auth.SignedInAccount
import com.zhelearn.csustplanet.data.grades.GradeRecord
import com.zhelearn.csustplanet.data.grades.GradeRepository
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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
    val username: String? = null,
    val results: GradeResults? = null,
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
    private val requestCaptcha: ReloginCaptchaRequester,
    private val onRestoredAccount: (SignedInAccount) -> Unit,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GradesUiState())
    val uiState = _uiState.asStateFlow()

    private var queryJob: Job? = null
    private var hasLoadedAccount = false

    fun loadFor(username: String?) {
        if (hasLoadedAccount && _uiState.value.username == username) return
        hasLoadedAccount = true
        queryJob?.cancel()
        val cached = username?.let(repository::peekCachedGrades)?.toResults()
        _uiState.update {
            GradesUiState(
                username = username,
                results = cached,
                isExporting = it.isExporting,
                exportMessageRes = it.exportMessageRes,
            )
        }
        query(username, readCache = cached == null)
    }

    fun refresh() {
        val state = _uiState.value
        if (state.isLoading) return
        hasLoadedAccount = true
        query(state.username, readCache = false)
    }

    fun exportGrades(username: String, destination: Uri) {
        if (_uiState.value.isExporting) return
        _uiState.update { it.copy(isExporting = true, exportMessageRes = null) }
        viewModelScope.launch {
            val message = try {
                if (repository.exportGrades(username, destination)) {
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

    private fun query(username: String?, readCache: Boolean) {
        _uiState.update { it.copy(isLoading = true, errorRes = null) }
        queryJob = viewModelScope.launch {
            try {
                if (readCache && username != null) {
                    repository.readCachedGrades(username)?.toResults()?.let { results ->
                        _uiState.update { it.copy(results = results) }
                    }
                }
                val refreshed = repository.refreshGrades(requestCaptcha)
                val results = refreshed.grades.toResults()
                _uiState.update {
                    it.copy(
                        username = refreshed.account.username,
                        results = results,
                        isLoading = false,
                        isSelectionMode = false,
                        selectedCourseIds = emptySet(),
                    )
                }
                onRestoredAccount(refreshed.account)
            } catch (error: Exception) {
                val message = error.gradeErrorMessage(R.string.grades_query_error)
                _uiState.update { it.copy(isLoading = false, errorRes = message) }
            }
        }
    }
}

@StringRes
internal fun Exception.gradeErrorMessage(@StringRes requestError: Int): Int = when (this) {
    is EduException.SessionRequest, is SessionInitException,
    is SsoException.Network, is SsoException.SessionRequest -> R.string.grades_network_error
    is SessionStorageException -> R.string.auth_storage_error
    is EducationSignInRequired, is EduException.NotLoggedIn, is SsoException.NotLoggedIn ->
        R.string.grades_sign_in_required
    is SsoException.LoginFailed -> R.string.auth_credentials_rejected
    is EduException, is SsoException -> requestError
    else -> throw this
}

private fun GradesUiState.filteredCourseIds(): Set<String> =
    filteredSemesters.flatMap { it.grades }.mapTo(mutableSetOf()) { it.courseId }

private fun List<GradeRecord>.toResults(): GradeResults {
    val semesters = groupBy { it.semester }.toSortedMap(reverseOrder()).map { (semester, grades) ->
        val summary = grades.statistics()
        SemesterGrades(semester, grades, gpa = summary.gpa, averageGrade = summary.averageGrade)
    }
    val hours = mapNotNull { it.detailSource?.totalHours }
    val distribution = groupingBy { it.gradePoint }.eachCount().entries
        .sortedByDescending { it.key }
        .map { GradePointBucket(gradePoint = it.key, courseCount = it.value) }
    return GradeResults(
        statistics = statistics(),
        semesters = semesters,
        totalHours = hours.sum().takeIf { hours.size == size },
        gradePointDistribution = distribution,
    )
}

private fun List<GradeRecord>.statistics(): GradeStatistics {
    val totalCredits = sumOf { it.credit }
    return GradeStatistics(
        gpa = weightedAverage(totalCredits) { it.gradePoint },
        averageGrade = if (isEmpty()) 0.0 else sumOf { it.grade }.toDouble() / size,
        weightedAverageGrade = weightedAverage(totalCredits) { it.grade.toDouble() },
        totalCredits = totalCredits,
        totalCourses = size,
    )
}

private inline fun List<GradeRecord>.weightedAverage(
    credits: Double,
    value: (GradeRecord) -> Double,
): Double = if (credits > 0) sumOf { value(it) * it.credit } / credits else 0.0
