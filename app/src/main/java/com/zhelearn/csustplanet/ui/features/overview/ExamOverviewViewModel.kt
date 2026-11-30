package com.zhelearn.csustplanet.ui.features.overview

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustkit.EduException
import com.zhelearn.csustkit.ExamScheduleQuery
import com.zhelearn.csustkit.SessionInitException
import com.zhelearn.csustkit.SsoException
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.auth.SessionStorageException
import com.zhelearn.csustplanet.data.exams.ExamRecord
import com.zhelearn.csustplanet.data.exams.ExamScheduleRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

internal data class ExamOverviewState(
    val exams: List<ExamRecord>? = null,
    val cachedAt: Long? = null,
    val loading: Boolean = false,
    @get:StringRes val error: Int? = null,
    val nowMillis: Long = System.currentTimeMillis(),
)

internal class ExamOverviewViewModel(private val repository: ExamScheduleRepository) : ViewModel() {
    private val mutable = MutableStateFlow(ExamOverviewState())
    val state = mutable.asStateFlow()
    private val clock = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000.milliseconds)
        }
    }

    init {
        viewModelScope.launch {
            combine(repository.cachedExams, clock) { cached, now ->
                ExamOverviewState(exams = cached?.value?.filter { now <= it.endsAtMillis }, cachedAt = cached?.cachedAt, nowMillis = now)
            }.collect { latest ->
                mutable.update { it.copy(exams = latest.exams, cachedAt = latest.cachedAt, nowMillis = latest.nowMillis) }
            }
        }
    }

    fun refresh() {
        if (mutable.value.loading) return
        mutable.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                repository.refreshExams(ExamScheduleQuery(academicYearSemester = null, semesterType = null))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val message = when (error) {
                    is EduException.NotLoggedIn, is SsoException.NotLoggedIn -> R.string.exam_schedule_sign_in_required
                    is EduException.SessionRequest, is SsoException.Network, is SsoException.SessionRequest,
                    is SessionInitException -> R.string.education_network_error
                    is SessionStorageException -> R.string.auth_storage_error
                    is SsoException.LoginFailed -> R.string.auth_credentials_rejected
                    else -> R.string.exam_schedule_query_error
                }
                mutable.update { it.copy(error = message) }
            } finally {
                mutable.update { it.copy(loading = false) }
            }
        }
    }

    fun clearError() = mutable.update { it.copy(error = null) }
}
