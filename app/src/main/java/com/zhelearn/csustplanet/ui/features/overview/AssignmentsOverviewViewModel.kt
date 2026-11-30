package com.zhelearn.csustplanet.ui.features.overview

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustkit.MoocException
import com.zhelearn.csustkit.SessionInitException
import com.zhelearn.csustkit.SsoException
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.auth.SessionStorageException
import com.zhelearn.csustplanet.data.mooc.MoocAssignmentRecord
import com.zhelearn.csustplanet.data.mooc.MoocRepository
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
    @get:StringRes val error: Int? = null,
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
                val message = when (error) {
                    is MoocException.NotLoggedIn, is SsoException.NotLoggedIn -> R.string.overview_mooc_sign_in_required
                    is MoocException.Network, is SsoException.Network, is SsoException.SessionRequest,
                    is SessionInitException -> R.string.education_network_error
                    is SessionStorageException -> R.string.auth_storage_error
                    is SsoException.LoginFailed -> R.string.auth_credentials_rejected
                    else -> R.string.overview_mooc_query_error
                }
                mutable.update { it.copy(error = message) }
            } finally {
                mutable.update { it.copy(loading = false) }
            }
        }
    }

    fun clearError() = mutable.update { it.copy(error = null) }
}
