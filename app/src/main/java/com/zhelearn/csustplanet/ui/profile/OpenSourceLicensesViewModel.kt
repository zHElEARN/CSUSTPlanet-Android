package com.zhelearn.csustplanet.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustplanet.data.licenses.OpenSourceLicense
import com.zhelearn.csustplanet.data.licenses.OpenSourceLicensesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal sealed interface LicensesState {
    data object Loading : LicensesState
    data object Error : LicensesState
    data class Loaded(val licenses: List<OpenSourceLicense>) : LicensesState
}

internal class OpenSourceLicensesViewModel(repository: OpenSourceLicensesRepository) : ViewModel() {
    private val mutableState = MutableStateFlow<LicensesState>(LicensesState.Loading)
    val state = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            mutableState.value = try {
                LicensesState.Loaded(repository.load())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                LicensesState.Error
            }
        }
    }
}
