package com.zhelearn.csustplanet.ui.features.electricity

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.FeatureChildRoute
import com.zhelearn.csustplanet.data.electricity.ElectricityRepository
import kotlinx.serialization.Serializable

@Serializable internal data object ElectricityRoute : NavKey

@Serializable
internal data class DormDetailRoute(val id: Long) : FeatureChildRoute {
    override val featureRoot: NavKey get() = ElectricityRoute
}

@Serializable
internal data class DormHistoryRoute(val id: Long) : FeatureChildRoute {
    override val featureRoot: NavKey get() = ElectricityRoute
}

internal fun EntryProviderScope<NavKey>.electricityEntries(repository: ElectricityRepository, onBack: () -> Unit, onOpen: (NavKey) -> Unit) {
    entry<ElectricityRoute> {
        val model = viewModel { ElectricityViewModel(repository) }; val state by model.state.collectAsStateWithLifecycle()
        DormListScreen(state, model, onBack, { onOpen(DormDetailRoute(it)) })
    }
    entry<DormDetailRoute> { route ->
        val model = viewModel { ElectricityViewModel(repository) }; val state by model.state.collectAsStateWithLifecycle()
        DormDetailScreen(route.id, state, model, onBack, { onOpen(DormHistoryRoute(route.id)) })
    }
    entry<DormHistoryRoute> { route ->
        val model = viewModel { ElectricityViewModel(repository) }; val state by model.state.collectAsStateWithLifecycle()
        DormHistoryScreen(route.id, state, model, onBack)
    }
}
