package com.zhelearn.csustplanet.ui.features.overview

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zhelearn.csustplanet.data.electricity.ElectricityRepository
import com.zhelearn.csustplanet.data.grades.GradeRepository
import com.zhelearn.csustplanet.ui.components.SnackbarMessage

@Composable
internal fun OverviewRoute(
    state: OverviewState,
    gradeRepository: GradeRepository,
    electricityRepository: ElectricityRepository,
    snackbarHostState: SnackbarHostState,
    onOpenSchedule: () -> Unit,
    onOpenGrades: () -> Unit,
    onOpenDorm: (Long?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val gradeModel = viewModel { GradeOverviewViewModel(gradeRepository) }
    val gradeState by gradeModel.state.collectAsStateWithLifecycle()
    val dormModel = viewModel { DormOverviewViewModel(electricityRepository) }
    val dormState by dormModel.state.collectAsStateWithLifecycle()
    SnackbarMessage(snackbarHostState, gradeState.error, gradeModel::clearError)
    SnackbarMessage(snackbarHostState, dormState.error, dormModel::clearError)
    OverviewScreen(state, gradeState, dormState, onOpenSchedule, onOpenGrades, onOpenDorm,
        gradeModel::refresh, dormModel::refresh, modifier)
}
