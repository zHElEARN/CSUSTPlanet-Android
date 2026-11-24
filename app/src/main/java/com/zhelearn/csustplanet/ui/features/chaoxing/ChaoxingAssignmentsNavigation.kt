package com.zhelearn.csustplanet.ui.features.chaoxing

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.data.auth.AuthRepository
import com.zhelearn.csustplanet.data.chaoxing.ChaoxingAssignmentsRepository
import kotlinx.serialization.Serializable

@Serializable
internal data object ChaoxingAssignmentsRoute : NavKey

@Serializable
private data class ChaoxingAssignmentDetailRoute(val url: String) : NavKey

internal fun EntryProviderScope<NavKey>.chaoxingAssignmentsEntries(
    repository: ChaoxingAssignmentsRepository,
    auth: AuthRepository,
    backStack: MutableList<NavKey>,
    onBack: () -> Unit,
) {
    entry<ChaoxingAssignmentsRoute> {
        val assignments = viewModel { ChaoxingAssignmentsViewModel(repository) }
        val state by assignments.uiState.collectAsStateWithLifecycle()
        ChaoxingAssignmentsScreen(
            state = state,
            onBack = onBack,
            onRefresh = assignments::refresh,
            onErrorShown = assignments::clearError,
            onOpenAssignment = { url ->
                if (backStack.lastOrNull() == ChaoxingAssignmentsRoute) {
                    backStack.add(ChaoxingAssignmentDetailRoute(url))
                }
            },
        )
    }
    entry<ChaoxingAssignmentDetailRoute> { route ->
        ChaoxingAssignmentDetailScreen(route.url, auth::exportCookies, onBack)
    }
}
