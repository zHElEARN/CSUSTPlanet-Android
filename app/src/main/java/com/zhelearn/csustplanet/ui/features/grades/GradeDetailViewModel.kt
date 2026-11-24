package com.zhelearn.csustplanet.ui.features.grades

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustkit.GradeDetail
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.grades.GradeRepository
import com.zhelearn.csustplanet.ui.features.educationErrorMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class GradeDetailUiState(
    val detail: GradeDetail? = null,
    val isLoading: Boolean = false,
    @get:StringRes val errorRes: Int? = null,
)

internal class GradeDetailViewModel(
    private val repository: GradeRepository,
    private val url: String,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GradeDetailUiState())
    val uiState = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, errorRes = null) }
        viewModelScope.launch {
            try {
                val detail = repository.getGradeDetail(url)
                _uiState.update { it.copy(detail = detail) }
            } catch (error: Exception) {
                val message = error.educationErrorMessage(
                    R.string.grades_detail_error,
                    R.string.grades_sign_in_required,
                )
                _uiState.update { it.copy(errorRes = message) }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun clearError() = _uiState.update { it.copy(errorRes = null) }
}
