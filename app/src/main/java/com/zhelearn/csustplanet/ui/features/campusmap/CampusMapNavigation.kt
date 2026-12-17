package com.zhelearn.csustplanet.ui.features.campusmap

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.data.campusmap.CampusMapRepository
import kotlinx.serialization.Serializable

@Serializable
internal data object CampusMapRoute : NavKey

@Serializable
private data object OnlineCampusMapRoute : NavKey

internal fun EntryProviderScope<NavKey>.campusMapEntries(
    repository: CampusMapRepository,
    backStack: MutableList<NavKey>,
    onBack: () -> Unit,
) {
    entry<CampusMapRoute> {
        val model = viewModel { CampusMapViewModel(repository) }
        val state by model.state.collectAsStateWithLifecycle()
        CampusMapScreen(
            state = state,
            onBack = onBack,
            onSelectCampus = model::selectCampus,
            onSelectTileLayer = model::selectTileLayer,
            onSelectCategory = model::selectCategory,
            onSearchQueryChange = model::updateSearchQuery,
            onSelectBuilding = model::selectBuilding,
            onClearSelectedBuilding = model::clearSelectedBuilding,
            onToggleBuildingsList = model::toggleBuildingsList,
            onOpenOnlineMap = { backStack.add(OnlineCampusMapRoute) },
            onClearError = model::clearError,
        )
    }
    entry<OnlineCampusMapRoute> {
        OnlineCampusMapScreen(onBack = onBack)
    }
}
