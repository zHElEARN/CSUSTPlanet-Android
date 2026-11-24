package com.zhelearn.csustplanet.ui.theme

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustplanet.data.ThemeMode
import com.zhelearn.csustplanet.data.UserPreferencesRepository
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal class AppearanceViewModel(
    private val preferences: UserPreferencesRepository,
) : ViewModel() {
    val themeMode: StateFlow<ThemeMode?> =
        preferences.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _saveFailed = MutableStateFlow(false)
    val saveFailed = _saveFailed.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            try {
                preferences.setThemeMode(mode)
            } catch (_: IOException) {
                _saveFailed.value = true
            }
        }
    }

    fun onSaveErrorShown() {
        _saveFailed.value = false
    }
}
