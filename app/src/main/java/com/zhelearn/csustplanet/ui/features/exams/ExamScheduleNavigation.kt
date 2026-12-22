package com.zhelearn.csustplanet.ui.features.exams

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.data.calendar.SystemCalendarExporter
import com.zhelearn.csustplanet.data.exams.ExamScheduleRepository
import kotlinx.serialization.Serializable

@Serializable
internal data object ExamScheduleRoute : NavKey

internal fun EntryProviderScope<NavKey>.examScheduleEntry(
    repository: ExamScheduleRepository,
    calendarExporter: SystemCalendarExporter,
    onBack: () -> Unit,
) {
    entry<ExamScheduleRoute> {
        val schedule = viewModel { ExamScheduleViewModel(repository, calendarExporter) }
        val state by schedule.uiState.collectAsStateWithLifecycle()
        ExamScheduleScreen(
            state = state,
            onBack = onBack,
            onRefresh = schedule::refreshExams,
            onRefreshSemesters = schedule::refreshSemesters,
            onSelectSemester = schedule::selectSemester,
            onSelectType = schedule::selectType,
            onExportToCalendar = schedule::exportToCalendar,
            onErrorShown = schedule::clearError,
            onNoticeShown = schedule::clearNotice,
        )
    }
}
