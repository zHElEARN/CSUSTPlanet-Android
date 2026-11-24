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
        val grades = gradeViewModel(repository, authState.value, requestCaptcha, onRestoredAccount)
        val gradeState by grades.uiState.collectAsStateWithLifecycle()
        GradeQueryScreen(
            state = gradeState,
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
                if (backStack.lastOrNull() == GradeQueryRoute) {
                    backStack.add(GradeDetailRoute(grade))
                }
            },
        )
    }
    entry<GradeDetailRoute> { route ->
        val grade = route.grade
        val detail: GradeDetailViewModel? = grade.detailSource?.let { source ->
            viewModel { GradeDetailViewModel(repository, source.url) }
        }
        val state = detail?.uiState?.collectAsStateWithLifecycle()?.value
        GradeDetailScreen(
            grade = grade,
            state = state ?: GradeDetailUiState(),
            onBack = onBack,
            onRefresh = { detail?.refresh() },
            onErrorShown = { detail?.clearError() },
        )
    }
    entry<GradeAnalysisRoute> {
        val grades = gradeViewModel(repository, authState.value, requestCaptcha, onRestoredAccount)
        val state by grades.uiState.collectAsStateWithLifecycle()
        GradeAnalysisScreen(
            state = state,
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
    val isRestoring = auth.action == AuthAction.Restore
    LaunchedEffect(isRestoring) {
        if (!isRestoring) model.refreshOnEntry()
    }
    return model
}
