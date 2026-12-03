package com.zhelearn.csustplanet.ui.features.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustplanet.data.overview.OverviewCard
import com.zhelearn.csustplanet.data.overview.OverviewSettings
import com.zhelearn.csustplanet.data.overview.OverviewSettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class OverviewSettingsState(
    val settings: OverviewSettings? = null,
    val saving: Boolean = false,
    val readFailed: Boolean = false,
    val saveFailed: Boolean = false,
)

internal class OverviewSettingsViewModel(private val repository: OverviewSettingsRepository) : ViewModel() {
    private val mutable = MutableStateFlow(OverviewSettingsState())
    val state = mutable.asStateFlow()

    init {
        viewModelScope.launch { repository.settings.collect { settings -> mutable.update { it.copy(settings = settings, readFailed = settings == null) } } }
    }

    fun setOrder(order: List<OverviewCard>) = save { repository.setOrder(order) }
    fun setCardHidden(card: OverviewCard, hidden: Boolean) = save { repository.setCardHidden(card, hidden) }
    fun setAutoSortEnabled(enabled: Boolean) = save { repository.setAutoSortEnabled(enabled) }
    fun setGradeHidden(hidden: Boolean) = save { repository.setGradeHidden(hidden) }
    fun setDormHidden(hidden: Boolean) = save { repository.setDormHidden(hidden) }
    fun reset() = save { repository.reset() }
    fun clearError() = mutable.update { it.copy(saveFailed = false) }

    private fun save(block: suspend () -> Unit) {
        if (mutable.value.saving || mutable.value.settings == null) return
        mutable.update { it.copy(saving = true) }
        viewModelScope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.update { it.copy(saveFailed = true) } }
            finally { mutable.update { it.copy(saving = false) } }
        }
    }
}
