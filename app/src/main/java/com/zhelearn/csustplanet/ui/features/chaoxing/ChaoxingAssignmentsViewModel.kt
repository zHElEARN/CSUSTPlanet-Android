package com.zhelearn.csustplanet.ui.features.chaoxing

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustkit.ChaoxingException
import com.zhelearn.csustkit.SessionInitException
import com.zhelearn.csustkit.SsoException
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.auth.SessionStorageException
import com.zhelearn.csustplanet.data.chaoxing.AssignmentRecord
import com.zhelearn.csustplanet.data.chaoxing.ChaoxingAssignmentsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class ChaoxingAssignmentsUiState(
    val assignments: List<AssignmentRecord>? = null,
    val cachedAt: Long? = null,
    val isLoading: Boolean = false,
    @get:StringRes val errorRes: Int? = null,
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
                _uiState.update { it.copy(assignments = cached?.value?.inDisplayOrder(), cachedAt = cached?.cachedAt) }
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
                val message = when (error) {
                    is ChaoxingException.NotLoggedIn, is SsoException.NotLoggedIn ->
                        R.string.chaoxing_assignments_sign_in_required
                    is ChaoxingException.Network, is SsoException.Network,
                    is SsoException.SessionRequest, is SessionInitException -> R.string.education_network_error
                    is SessionStorageException -> R.string.auth_storage_error
                    is SsoException.LoginFailed -> R.string.auth_credentials_rejected
                    is ChaoxingException, is SsoException -> R.string.chaoxing_assignments_query_error
                    else -> R.string.chaoxing_assignments_query_error
                }
                _uiState.update { it.copy(errorRes = message) }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun clearError() = _uiState.update { it.copy(errorRes = null) }
}

private fun List<AssignmentRecord>.inDisplayOrder(): List<AssignmentRecord> {
    val (completed, unfinished) = partition { it.isCompleted }
    return unfinished.sortedWith(compareBy(nullsLast()) { it.deadlineMillis }) + completed
}
