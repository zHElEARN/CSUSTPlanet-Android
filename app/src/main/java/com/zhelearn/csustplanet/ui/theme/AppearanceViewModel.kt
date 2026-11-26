package com.zhelearn.csustplanet.ui.theme

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustplanet.data.ThemeMode
import com.zhelearn.csustplanet.data.UserPreferencesRepository
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class AppearanceViewModel(
    private val preferences: UserPreferencesRepository,
) : ViewModel() {
    private val _themeMode = MutableStateFlow<ThemeMode?>(null)
    val themeMode = _themeMode.asStateFlow()

    private val _saveFailed = MutableStateFlow(false)
    val saveFailed = _saveFailed.asStateFlow()
    private val writeMutex = Mutex()

    init {
        viewModelScope.launch {
            preferences.themeMode.collect { _themeMode.value = it }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            writeMutex.withLock {
                try {
                    preferences.setThemeMode(mode)
                } catch (_: IOException) {
                    _saveFailed.value = true
                }
            }
        }
    }

    fun onSaveErrorShown() {
        _saveFailed.value = false
    }
}
