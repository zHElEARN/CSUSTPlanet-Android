package com.zhelearn.csustplanet.ui.features.chaoxing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustkit.ChaoxingAssignment
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.chaoxing.ChaoxingAssignmentsRepository
import com.zhelearn.csustplanet.ui.components.ErrorMessage
import com.zhelearn.csustplanet.ui.components.toErrorMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class ChaoxingAssignmentsUiState(
    val assignments: List<ChaoxingAssignmentUiItem>? = null,
    val cachedAt: Long? = null,
    val isLoading: Boolean = false,
    val error: ErrorMessage? = null,
)

internal data class ChaoxingAssignmentUiItem(
    val assignment: ChaoxingAssignment,
    val statusText: String,
    val needsAction: Boolean,
)

internal class ChaoxingAssignmentsViewModel(
    private val repository: ChaoxingAssignmentsRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ChaoxingAssignmentsUiState())
    val uiState = _uiState.asStateFlow()

    private val cacheReady = CompletableDeferred<Unit>()
    private val cacheLoad = viewModelScope.launch {
        try {
            repository.cachedAssignments.collect { cached ->
                val assignments = cached?.value?.inDisplayOrder()
                _uiState.update { it.copy(assignments = assignments, cachedAt = cached?.cachedAt) }
                cacheReady.complete(Unit)
            }
        } finally {
            cacheReady.complete(Unit)
        }
    }
    init {
        refresh()
    }

    fun refresh() {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            try {
                cacheReady.await()
                repository.refreshAssignments()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update { it.copy(error = error.toErrorMessage(R.string.chaoxing_assignments_query_error)) }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun clearError() = _uiState.update { it.copy(error = null) }
}

private fun List<ChaoxingAssignment>.inDisplayOrder(): List<ChaoxingAssignmentUiItem> {
    val items = map { assignment ->
        ChaoxingAssignmentUiItem(assignment, assignment.status.displayName(), assignment.needsAction())
    }
    val (actionable, other) = items.partition { it.needsAction }
    return actionable.sortedBy { it.assignment.deadline } + other
}

internal fun List<ChaoxingAssignment>.actionableAssignmentsSortedByDeadline(): List<ChaoxingAssignment> =
    filter { it.needsAction() }.sortedBy { it.deadline }
