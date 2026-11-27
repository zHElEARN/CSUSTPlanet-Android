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
        OverviewSettingsScreen(state, onBack, model::setOrder, model::setGradeHidden, model::setDormHidden, model::reset, model::clearError)
    }
}
