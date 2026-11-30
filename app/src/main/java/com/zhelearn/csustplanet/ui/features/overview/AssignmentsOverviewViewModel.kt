package com.zhelearn.csustplanet.ui.features.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.mooc.MoocAssignmentRecord
import com.zhelearn.csustplanet.data.mooc.MoocRepository
import com.zhelearn.csustplanet.ui.components.ErrorMessage
import com.zhelearn.csustplanet.ui.components.toErrorMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

internal data class OverviewAssignment(val courseName: String, val assignment: MoocAssignmentRecord)

internal data class AssignmentsOverviewState(
    val assignments: List<OverviewAssignment>? = null,
    val cachedAt: Long? = null,
    val loading: Boolean = false,
    val error: ErrorMessage? = null,
    val nowMillis: Long = System.currentTimeMillis(),
)

internal class AssignmentsOverviewViewModel(private val repository: MoocRepository) : ViewModel() {
    private val mutable = MutableStateFlow(AssignmentsOverviewState())
    val state = mutable.asStateFlow()
    private val clock = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000.milliseconds)
        }
    }

    init {
        viewModelScope.launch {
            combine(repository.cachedGroups, clock) { cached, now ->
                val assignments = cached?.value?.flatMap { group ->
                    group.assignments.filter { it.canSubmit && !it.submitted }
                        .map { OverviewAssignment(group.course.name, it) }
                }?.sortedBy { it.assignment.deadline }
                AssignmentsOverviewState(assignments = assignments, cachedAt = cached?.cachedAt, nowMillis = now)
            }.collect { latest ->
                mutable.update { it.copy(assignments = latest.assignments, cachedAt = latest.cachedAt, nowMillis = latest.nowMillis) }
            }
        }
    }

    fun refresh() {
        if (mutable.value.loading) return
        mutable.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                repository.refreshGroups()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutable.update { it.copy(error = error.toErrorMessage(R.string.overview_mooc_query_error)) }
            } finally {
                mutable.update { it.copy(loading = false) }
            }
        }
    }

    fun clearError() = mutable.update { it.copy(error = null) }
}
