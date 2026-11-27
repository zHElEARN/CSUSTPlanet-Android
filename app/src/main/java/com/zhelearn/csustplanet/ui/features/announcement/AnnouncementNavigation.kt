package com.zhelearn.csustplanet.ui.features.announcement

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.data.announcement.AnnouncementRepository
import kotlinx.serialization.Serializable

@Serializable
internal data object AnnouncementRoute : NavKey

internal fun EntryProviderScope<NavKey>.announcementEntry(repository: AnnouncementRepository, onBack: () -> Unit) {
    entry<AnnouncementRoute> {
        val model = viewModel { AnnouncementListViewModel(repository) }
        val state by model.state.collectAsStateWithLifecycle()
        AnnouncementListScreen(state, onBack, model::refresh, model::clearError)
    }
}
