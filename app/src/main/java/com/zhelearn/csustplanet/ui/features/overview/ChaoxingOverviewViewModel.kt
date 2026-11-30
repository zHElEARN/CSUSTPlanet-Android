package com.zhelearn.csustplanet.ui.features.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustkit.ChaoxingAssignment
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.chaoxing.ChaoxingAssignmentsRepository
import com.zhelearn.csustplanet.ui.components.ErrorMessage
import com.zhelearn.csustplanet.ui.components.toErrorMessage
import com.zhelearn.csustplanet.ui.features.chaoxing.actionableAssignmentsSortedByDeadline
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

internal data class ChaoxingOverviewState(
    val assignments: List<ChaoxingAssignment>? = null,
    val cachedAt: Long? = null,
    val loading: Boolean = false,
    val error: ErrorMessage? = null,
    val nowMillis: Long = System.currentTimeMillis(),
)

internal class ChaoxingOverviewViewModel(private val repository: ChaoxingAssignmentsRepository) : ViewModel() {
    private val mutable = MutableStateFlow(ChaoxingOverviewState())
    val state = mutable.asStateFlow()
    private val clock = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000.milliseconds)
        }
    }

    init {
        viewModelScope.launch {
            repository.cachedAssignments
                .map { cached -> cached?.let { it.copy(value = it.value.actionableAssignmentsSortedByDeadline()) } }
                .combine(clock) { cached, now ->
                    ChaoxingOverviewState(assignments = cached?.value, cachedAt = cached?.cachedAt, nowMillis = now)
                }
                .collect { latest ->
                    mutable.update { it.copy(assignments = latest.assignments, cachedAt = latest.cachedAt, nowMillis = latest.nowMillis) }
                }
        }
    }

    fun refresh() {
        if (mutable.value.loading) return
        mutable.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                repository.refreshAssignments()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutable.update { it.copy(error = error.toErrorMessage(R.string.chaoxing_assignments_query_error)) }
            } finally {
                mutable.update { it.copy(loading = false) }
            }
        }
    }

    fun clearError() = mutable.update { it.copy(error = null) }
}
