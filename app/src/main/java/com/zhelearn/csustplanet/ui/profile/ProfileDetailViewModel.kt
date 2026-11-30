package com.zhelearn.csustplanet.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustkit.EduProfile
import com.zhelearn.csustkit.MoocProfile
import com.zhelearn.csustkit.SsoProfile
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.profile.ProfileRepository
import com.zhelearn.csustplanet.ui.components.ErrorMessage
import com.zhelearn.csustplanet.ui.components.toErrorMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class ProfileDetailState(
    val sso: SsoProfile? = null,
    val education: EduProfile? = null,
    val mooc: MoocProfile? = null,
    val loadingSso: Boolean = false,
    val loadingEducation: Boolean = false,
    val loadingMooc: Boolean = false,
    val refreshing: Boolean = false,
    val error: ErrorMessage? = null,
)

internal class ProfileDetailViewModel(private val repository: ProfileRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(ProfileDetailState())
    val state = mutableState.asStateFlow()

    init { refreshAll() }

    fun refreshAll() {
        if (mutableState.value.refreshing) return
        mutableState.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            val jobs = listOf(refreshSso(), refreshEducation(), refreshMooc())
            jobs.forEach { it?.join() }
            mutableState.update { it.copy(refreshing = false) }
        }
    }
    fun refreshSso() = load(
        isLoading = { it.loadingSso },
        setLoading = { state, loading -> state.copy(loadingSso = loading) },
        error = R.string.profile_detail_sso_error,
        fetch = repository::getSsoProfile,
        apply = { state, value -> state.copy(sso = value) },
    )
    fun refreshEducation() = load(
        isLoading = { it.loadingEducation },
        setLoading = { state, loading -> state.copy(loadingEducation = loading) },
        error = R.string.profile_detail_edu_error,
        fetch = repository::getEduProfile,
        apply = { state, value -> state.copy(education = value) },
    )
    fun refreshMooc() = load(
        isLoading = { it.loadingMooc },
        setLoading = { state, loading -> state.copy(loadingMooc = loading) },
        error = R.string.profile_detail_mooc_error,
        fetch = repository::getMoocProfile,
        apply = { state, value -> state.copy(mooc = value) },
    )
    fun clearError() = mutableState.update { it.copy(error = null) }

    private fun <T> load(
        isLoading: (ProfileDetailState) -> Boolean,
        setLoading: (ProfileDetailState, Boolean) -> ProfileDetailState,
        error: Int,
        fetch: suspend () -> T,
        apply: (ProfileDetailState, T) -> ProfileDetailState,
    ): kotlinx.coroutines.Job? {
        if (isLoading(mutableState.value)) return null
        mutableState.update { setLoading(it, true) }
        return viewModelScope.launch {
            try {
                val value = fetch()
                mutableState.update { apply(it, value) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(error = e.toErrorMessage(error)) }
            } finally {
                mutableState.update { setLoading(it, false) }
            }
        }
    }
}
