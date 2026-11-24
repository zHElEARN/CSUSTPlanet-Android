package com.zhelearn.csustplanet.ui.features.grades

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.GradeDetailRoute
import com.zhelearn.csustplanet.GradeQueryRoute
import com.zhelearn.csustplanet.data.auth.ReloginCaptchaRequester
import com.zhelearn.csustplanet.data.auth.SignedInAccount
import com.zhelearn.csustplanet.data.grades.GradeRepository
import com.zhelearn.csustplanet.ui.auth.AuthAction
import com.zhelearn.csustplanet.ui.auth.AuthUiState
import kotlinx.serialization.Serializable

@Serializable
internal data object GradeAnalysisRoute : NavKey

internal fun EntryProviderScope<NavKey>.gradeEntries(
    repository: GradeRepository,
    authState: State<AuthUiState>,
    backStack: NavBackStack<NavKey>,
    onBack: () -> Unit,
    requestCaptcha: ReloginCaptchaRequester,
    onRestoredAccount: (SignedInAccount) -> Unit,
) {
    entry<GradeQueryRoute> {
        val auth = authState.value
        val username = auth.account?.username
        val grades = gradeViewModel(repository, auth, requestCaptcha, onRestoredAccount)
        val gradeState by grades.uiState.collectAsStateWithLifecycle()
        GradeQueryScreen(
            state = gradeState,
            authState = auth,
            onBack = onBack,
            onRefresh = grades::refresh,
            onExport = grades::exportGrades,
            onErrorShown = grades::clearError,
            onExportMessageShown = grades::clearExportMessage,
            onSearchTextChange = grades::setSearchText,
            onStartSelection = grades::startSelection,
            onCancelSelection = grades::cancelSelection,
            onSelectAll = grades::selectAll,
            onClearSelection = grades::clearSelection,
            onToggleSelection = grades::toggleSelection,
            onOpenGrade = { grade ->
                if (username != null && backStack.lastOrNull() == GradeQueryRoute) {
                    backStack.add(GradeDetailRoute(username, grade))
                }
            },
        )
    }
    entry<GradeDetailRoute> { route ->
        val auth = authState.value
        val grade = route.grade.takeIf { auth.account?.username == route.username }
        val detail: GradeDetailViewModel? = grade?.detailSource?.let { source ->
            viewModel { GradeDetailViewModel(repository, source.url) }
        }
        val state = detail?.uiState?.collectAsStateWithLifecycle()?.value
        GradeDetailScreen(
            grade = grade,
            state = state ?: GradeDetailUiState(),
            isRestoring = auth.action == AuthAction.Restore,
            onBack = onBack,
            onRefresh = { detail?.refresh() },
            onErrorShown = { detail?.clearError() },
        )
    }
    entry<GradeAnalysisRoute> {
        val auth = authState.value
        val grades = gradeViewModel(repository, auth, requestCaptcha, onRestoredAccount)
        val state by grades.uiState.collectAsStateWithLifecycle()
        GradeAnalysisScreen(
            state = state,
            authState = auth,
            onBack = onBack,
            onRefresh = grades::refresh,
            onErrorShown = grades::clearError,
        )
    }
}

@Composable
private fun gradeViewModel(
    repository: GradeRepository,
    auth: AuthUiState,
    requestCaptcha: ReloginCaptchaRequester,
    onRestoredAccount: (SignedInAccount) -> Unit,
): GradesViewModel {
    val model: GradesViewModel = viewModel { GradesViewModel(repository, requestCaptcha, onRestoredAccount) }
    val username = auth.account?.username
    val isRestoring = auth.action == AuthAction.Restore
    LaunchedEffect(username, isRestoring) {
        if (!isRestoring) model.loadFor(username)
    }
    return model
}
