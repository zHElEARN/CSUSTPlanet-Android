package com.zhelearn.csustplanet.ui.features.overview

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zhelearn.csustplanet.data.grades.GradeRepository
import com.zhelearn.csustplanet.ui.components.SnackbarMessage

@Composable
internal fun OverviewRoute(
    state: OverviewState,
    gradeRepository: GradeRepository,
    snackbarHostState: SnackbarHostState,
    onOpenSchedule: () -> Unit,
    onOpenGrades: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gradeModel = viewModel { GradeOverviewViewModel(gradeRepository) }
    val gradeState by gradeModel.state.collectAsStateWithLifecycle()
    SnackbarMessage(snackbarHostState, gradeState.error, gradeModel::clearError)
    OverviewScreen(state, gradeState, onOpenSchedule, onOpenGrades, gradeModel::refresh, modifier)
}
