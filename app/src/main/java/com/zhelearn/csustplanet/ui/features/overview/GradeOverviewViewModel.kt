package com.zhelearn.csustplanet.ui.features.overview

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustkit.GradeStatistics
import com.zhelearn.csustkit.gradeStatistics
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.grades.GradeRepository
import com.zhelearn.csustplanet.data.grades.toRustGrades
import com.zhelearn.csustplanet.ui.features.educationErrorMessage
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class GradeOverviewState(
    val statistics: GradeStatistics? = null,
    val cachedAt: Long? = null,
    val isLoading: Boolean = false,
    @get:StringRes val error: Int? = null,
)

internal class GradeOverviewViewModel(private val repository: GradeRepository) : ViewModel() {
    private val mutable = MutableStateFlow(GradeOverviewState())
    val state = mutable.asStateFlow()

    init {
        viewModelScope.launch {
            repository.cachedGrades.collect { cached ->
                val statistics = cached?.value?.let { gradeStatistics(it.toRustGrades()) }
                mutable.update { it.copy(statistics = statistics, cachedAt = cached?.cachedAt) }
            }
        }
    }

    fun refresh() {
        if (mutable.value.isLoading) return
        mutable.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                repository.refreshGrades()
            } catch (error: CancellationException) {
                throw error
            } catch (_: IOException) {
                mutable.update { it.copy(error = R.string.grades_query_error) }
            } catch (error: Exception) {
                mutable.update { it.copy(error = error.educationErrorMessage(R.string.grades_query_error, R.string.grades_sign_in_required)) }
            } finally {
                mutable.update { it.copy(isLoading = false) }
            }
        }
    }

    fun clearError() = mutable.update { it.copy(error = null) }
}
