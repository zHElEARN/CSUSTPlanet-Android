package com.zhelearn.csustplanet.ui.features.physics

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.data.physics.PhysicsRepository
import kotlinx.serialization.Serializable

@Serializable internal data object PhysicsScheduleRoute : NavKey
@Serializable internal data object PhysicsGradesRoute : NavKey
@Serializable private data object PhysicsLoginRoute : NavKey

internal fun EntryProviderScope<NavKey>.physicsEntries(repository: PhysicsRepository, backStack: MutableList<NavKey>, onBack: () -> Unit) {
    entry<PhysicsScheduleRoute> {
        val model = viewModel { PhysicsScheduleViewModel(repository) }
        val state by model.state.collectAsStateWithLifecycle()
        PhysicsScheduleScreen(state, onBack, model::refresh, model::clearMessage) { backStack.add(PhysicsLoginRoute) }
    }
    entry<PhysicsGradesRoute> {
        val model = viewModel { PhysicsGradesViewModel(repository) }
        val state by model.state.collectAsStateWithLifecycle()
        PhysicsGradesScreen(state, onBack, model::refresh, model::clearMessage) { backStack.add(PhysicsLoginRoute) }
    }
    entry<PhysicsLoginRoute> {
        val model = viewModel { PhysicsLoginViewModel(repository) }
        val state by model.state.collectAsStateWithLifecycle()
        PhysicsLoginScreen(state, model::username, model::password, model::login, model::clearMessage) {
            repository.loginClosed()
            onBack()
        }
    }
}
