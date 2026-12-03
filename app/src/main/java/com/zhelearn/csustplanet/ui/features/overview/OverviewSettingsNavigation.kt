package com.zhelearn.csustplanet.ui.features.overview

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.data.overview.OverviewSettingsRepository
import kotlinx.serialization.Serializable

@Serializable internal data object OverviewSettingsRoute : NavKey

internal fun EntryProviderScope<NavKey>.overviewSettingsEntry(repository: OverviewSettingsRepository, onBack: () -> Unit) {
    entry<OverviewSettingsRoute> {
        val model = viewModel { OverviewSettingsViewModel(repository) }
        val state by model.state.collectAsStateWithLifecycle()
        OverviewSettingsScreen(
            state = state,
            onBack = onBack,
            onOrder = model::setOrder,
            onCardHidden = model::setCardHidden,
            onAutoSortEnabled = model::setAutoSortEnabled,
            onGradeHidden = model::setGradeHidden,
            onDormHidden = model::setDormHidden,
            onReset = model::reset,
            onClearError = model::clearError,
        )
    }
}
