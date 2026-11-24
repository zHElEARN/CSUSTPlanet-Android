package com.zhelearn.csustplanet.ui.features.grades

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
import com.zhelearn.csustplanet.data.auth.CaptchaChallenge
import com.zhelearn.csustplanet.data.grades.GradeRepository
import com.zhelearn.csustplanet.ui.auth.AuthAction
import com.zhelearn.csustplanet.ui.auth.AuthUiState

internal fun EntryProviderScope<NavKey>.gradeEntries(
    repository: GradeRepository,
    authState: State<AuthUiState>,
    backStack: NavBackStack<NavKey>,
    onBack: () -> Unit,
    onOpenLogin: () -> Unit,
    onRequireSignIn: (CaptchaChallenge?) -> Unit,
) {
    entry<GradeQueryRoute> {
        val auth = authState.value
        val username = auth.account?.username
        val grades: GradeQueryViewModel = viewModel { GradeQueryViewModel(repository, username) }
        val gradeState by grades.uiState.collectAsStateWithLifecycle()
        LaunchedEffect(username) { grades.loadFor(username) }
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
            onSignIn = {
                if (backStack.lastOrNull() == GradeQueryRoute) {
                    if (gradeState.requiresSignIn) {
                        onRequireSignIn(grades.prepareSignIn())
                    }
                    onOpenLogin()
                }
            },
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
}
