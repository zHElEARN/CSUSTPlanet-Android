package com.zhelearn.csustplanet.ui.features.grades

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.GradeDetailRoute
import com.zhelearn.csustplanet.GradeQueryRoute
import com.zhelearn.csustplanet.data.grades.GradeRepository
import kotlinx.serialization.Serializable

@Serializable
internal data object GradeAnalysisRoute : NavKey

internal fun EntryProviderScope<NavKey>.gradeEntries(
    repository: GradeRepository,
    backStack: NavBackStack<NavKey>,
    onBack: () -> Unit,
) {
    entry<GradeQueryRoute> {
        val grades = viewModel { GradesViewModel(repository) }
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
        val grades = viewModel { GradesViewModel(repository) }
        val state by grades.uiState.collectAsStateWithLifecycle()
        GradeAnalysisScreen(
            state = state,
            onBack = onBack,
            onRefresh = grades::refresh,
            onErrorShown = grades::clearError,
        )
    }
}
