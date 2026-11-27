package com.zhelearn.csustplanet.ui.features.overview

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zhelearn.csustplanet.data.overview.OverviewSettingsRepository
import com.zhelearn.csustplanet.data.announcement.AnnouncementRepository
import com.zhelearn.csustplanet.ui.components.CenteredLoadingIndicator
import com.zhelearn.csustplanet.ui.components.EmptyState
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.electricity.ElectricityRepository
import com.zhelearn.csustplanet.data.grades.GradeRepository
import com.zhelearn.csustplanet.data.mooc.MoocRepository
import com.zhelearn.csustplanet.data.chaoxing.ChaoxingAssignmentsRepository
import com.zhelearn.csustplanet.data.exams.ExamScheduleRepository
import com.zhelearn.csustplanet.ui.components.SnackbarMessage

@Composable
internal fun OverviewRoute(
    state: OverviewState,
    announcementRepository: AnnouncementRepository,
    overviewSettingsRepository: OverviewSettingsRepository,
    onOpenAnnouncements: () -> Unit,
    gradeRepository: GradeRepository,
    electricityRepository: ElectricityRepository,
    moocRepository: MoocRepository,
    chaoxingRepository: ChaoxingAssignmentsRepository,
    examRepository: ExamScheduleRepository,
    snackbarHostState: SnackbarHostState,
    onOpenSchedule: () -> Unit,
    onOpenGrades: () -> Unit,
    onOpenDorm: (Long?) -> Unit,
    onOpenAssignments: () -> Unit,
    onOpenChaoxing: () -> Unit,
    onOpenExams: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settingsModel = viewModel { OverviewSettingsViewModel(overviewSettingsRepository) }
    val settingsState by settingsModel.state.collectAsStateWithLifecycle()
    val announcementModel = viewModel { AnnouncementOverviewViewModel(announcementRepository) }
    val announcementState by announcementModel.state.collectAsStateWithLifecycle()
    val gradeModel = viewModel { GradeOverviewViewModel(gradeRepository) }
    val gradeState by gradeModel.state.collectAsStateWithLifecycle()
    val dormModel = viewModel { DormOverviewViewModel(electricityRepository) }
    val dormState by dormModel.state.collectAsStateWithLifecycle()
    val assignmentsModel = viewModel { AssignmentsOverviewViewModel(moocRepository) }
    val assignmentsState by assignmentsModel.state.collectAsStateWithLifecycle()
    val chaoxingModel = viewModel { ChaoxingOverviewViewModel(chaoxingRepository) }
    val chaoxingState by chaoxingModel.state.collectAsStateWithLifecycle()
    val examModel = viewModel { ExamOverviewViewModel(examRepository) }
    val examState by examModel.state.collectAsStateWithLifecycle()
    SnackbarMessage(snackbarHostState, R.string.overview_settings_save_error.takeIf { settingsState.saveFailed }, settingsModel::clearError)
    SnackbarMessage(snackbarHostState, announcementState.error, announcementModel::clearError)
    SnackbarMessage(snackbarHostState, gradeState.error, gradeModel::clearError)
    SnackbarMessage(snackbarHostState, dormState.error, dormModel::clearError)
    SnackbarMessage(snackbarHostState, assignmentsState.error, assignmentsModel::clearError)
    SnackbarMessage(snackbarHostState, chaoxingState.error, chaoxingModel::clearError)
    SnackbarMessage(snackbarHostState, examState.error, examModel::clearError)
    val settings = settingsState.settings
    if (settings == null) {
        if (settingsState.readFailed) EmptyState(R.string.overview_settings_read_error, modifier)
        else CenteredLoadingIndicator(modifier)
        return
    }
    OverviewScreen(
        settings = settings,
        settingsSaving = settingsState.saving,
        onGradeHidden = settingsModel::setGradeHidden,
        onDormHidden = settingsModel::setDormHidden,
        state = state,
        announcementState = announcementState,
        onOpenAnnouncements = onOpenAnnouncements,
        onMarkAnnouncementsRead = announcementModel::markAllRead,
        gradeState = gradeState,
        dormState = dormState,
        assignmentsState = assignmentsState,
        chaoxingState = chaoxingState,
        examState = examState,
        onOpenSchedule = onOpenSchedule,
        onOpenGrades = onOpenGrades,
        onOpenDorm = onOpenDorm,
        onOpenAssignments = onOpenAssignments,
        onOpenChaoxing = onOpenChaoxing,
        onOpenExams = onOpenExams,
        onRefreshGrades = gradeModel::refresh,
        onRefreshDorm = dormModel::refresh,
        onRefreshAssignments = assignmentsModel::refresh,
        onRefreshChaoxing = chaoxingModel::refresh,
        onRefreshExams = examModel::refresh,
        modifier = modifier,
    )
}
