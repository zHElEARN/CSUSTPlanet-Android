package com.zhelearn.csustplanet.ui.profile.network

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustplanet.data.UserPreferencesRepository
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class NetworkSettingsState(
    val enabled: Boolean = false,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val saveFailed: Boolean = false,
)

internal class NetworkSettingsViewModel(private val preferences: UserPreferencesRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(NetworkSettingsState())
    val state = mutableState.asStateFlow()

    init { viewModelScope.launch { mutableState.update { it.copy(enabled = preferences.readWebVpnEnabled(), loading = false) } } }

    fun setEnabled(enabled: Boolean) {
        if (mutableState.value.saving) return
        mutableState.update { it.copy(saving = true) }
        viewModelScope.launch {
            try {
                preferences.setWebVpnEnabled(enabled)
                mutableState.update { it.copy(enabled = enabled) }
            } catch (_: IOException) {
                mutableState.update { it.copy(saveFailed = true) }
            } finally {
                mutableState.update { it.copy(saving = false) }
            }
        }
    }
    fun clearError() = mutableState.update { it.copy(saveFailed = false) }
}
