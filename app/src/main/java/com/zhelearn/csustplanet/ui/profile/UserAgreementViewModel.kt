package com.zhelearn.csustplanet.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustplanet.data.UserPreferencesRepository
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class UserAgreementState(
    val accepted: Boolean? = null,
    val saving: Boolean = false,
    val saveFailed: Boolean = false,
)

internal class UserAgreementViewModel(private val preferences: UserPreferencesRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(UserAgreementState())
    val state = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.userAgreementAccepted.collect { accepted ->
                mutableState.update { it.copy(accepted = accepted) }
            }
        }
    }

    fun accept() {
        val current = mutableState.value
        if (current.accepted != false || current.saving) return
        mutableState.value = current.copy(saving = true, saveFailed = false)
        viewModelScope.launch {
            try {
                preferences.acceptUserAgreement()
                mutableState.value = UserAgreementState(accepted = true)
            } catch (_: IOException) {
                mutableState.update { it.copy(saving = false, saveFailed = true) }
            }
        }
    }

    fun clearSaveError() = mutableState.update { it.copy(saveFailed = false) }
}
