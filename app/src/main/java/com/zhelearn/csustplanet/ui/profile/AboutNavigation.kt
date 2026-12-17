package com.zhelearn.csustplanet.ui.profile

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.AboutRoute
import com.zhelearn.csustplanet.data.contributors.ContributorsRepository
import com.zhelearn.csustplanet.data.licenses.OpenSourceLicensesRepository
import kotlinx.serialization.Serializable

@Serializable
internal data object OpenSourceLicensesRoute : NavKey

@Serializable
internal data class OpenSourceLicenseDetailRoute(val id: String) : NavKey

@Serializable
internal data object ContributorsRoute : NavKey

internal fun EntryProviderScope<NavKey>.aboutEntries(
    repository: OpenSourceLicensesRepository,
    contributorsRepository: ContributorsRepository,
    backStack: NavBackStack<NavKey>,
    onBack: () -> Unit,
) {
    entry<AboutRoute> {
        AboutScreen(
            onBack = onBack,
            onOpenLicenses = { backStack.add(OpenSourceLicensesRoute) },
            onOpenContributors = { backStack.add(ContributorsRoute) },
        )
    }
    entry<OpenSourceLicensesRoute> {
        val model = viewModel { OpenSourceLicensesViewModel(repository) }
        val state by model.state.collectAsStateWithLifecycle()
        OpenSourceLicensesScreen(state, onBack) { id -> backStack.add(OpenSourceLicenseDetailRoute(id)) }
    }
    entry<OpenSourceLicenseDetailRoute> { route ->
        val model = viewModel { OpenSourceLicensesViewModel(repository) }
        val state by model.state.collectAsStateWithLifecycle()
        OpenSourceLicenseDetailScreen(state, route.id, onBack)
    }
    entry<ContributorsRoute> {
        val model = viewModel { ContributorsViewModel(contributorsRepository) }
        val contributors by model.contributors.collectAsStateWithLifecycle()
        ContributorsScreen(contributors, onBack)
    }
}
