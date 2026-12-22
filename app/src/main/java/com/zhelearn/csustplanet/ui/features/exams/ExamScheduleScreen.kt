package com.zhelearn.csustplanet.ui.features.exams

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhelearn.csustkit.SemesterType
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.calendar.SystemCalendarPermissions
import com.zhelearn.csustplanet.ui.components.CalendarPermissionDeniedDialog
import com.zhelearn.csustplanet.ui.components.CenteredLoadingIndicator
import com.zhelearn.csustplanet.ui.components.EmptyState
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.RefreshableContent
import com.zhelearn.csustplanet.ui.components.SnackbarMessage
import com.zhelearn.csustplanet.ui.components.centeredContentWidth
import java.time.Instant
import java.time.ZoneId

@Composable
internal fun ExamScheduleScreen(
    state: ExamScheduleUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRefreshSemesters: () -> Unit,
    onSelectSemester: (String?) -> Unit,
    onSelectType: (SemesterType?) -> Unit,
    onExportToCalendar: () -> Unit,
    onErrorShown: () -> Unit,
    onNoticeShown: () -> Unit,
) {
    val context = LocalContext.current
    val exams = state.exams.orEmpty()
    var showFilter by rememberSaveable { mutableStateOf(false) }
    var showPermissionDeniedDialog by rememberSaveable { mutableStateOf(false) }
    val snackbarHost = remember { SnackbarHostState() }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        if (SystemCalendarPermissions.isGranted(context)) {
            onExportToCalendar()
        } else {
            showPermissionDeniedDialog = true
        }
    }
    SnackbarMessage(snackbarHost, state.error, onErrorShown)
    SnackbarMessage(snackbarHost, state.noticeRes, onNoticeShown)

    Scaffold(
        topBar = {
            PageTopAppBar(
                title = stringResource(R.string.feature_exam_schedule),
                onBack = onBack,
                subtitle = stringResource(R.string.exam_schedule_count, exams.size),
            ) {
                IconButton(onClick = onRefresh, enabled = !state.isLoadingExams) {
                    Icon(
                        Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.exam_schedule_refresh),
                    )
                }
                IconButton(onClick = { showFilter = true }, enabled = !state.isLoadingExams) {
                    Icon(
                        Icons.Outlined.Tune,
                        contentDescription = stringResource(R.string.exam_schedule_filter),
                    )
                }
                IconButton(
                    onClick = {
                        if (SystemCalendarPermissions.isGranted(context)) {
                            onExportToCalendar()
                        } else {
                            permissionLauncher.launch(SystemCalendarPermissions.required)
                        }
                    },
                    enabled = exams.isNotEmpty() && !state.isLoadingExams && !state.isExportingCalendar,
                ) {
                    if (state.isExportingCalendar) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            Icons.Outlined.EditCalendar,
                            contentDescription = stringResource(R.string.exam_schedule_export_calendar),
                        )
                    }
                }
            }
        },
        snackbarHost = { if (!showFilter) SnackbarHost(snackbarHost) },
    ) { padding ->
        val contentModifier = Modifier.fillMaxSize()
            .padding(padding)
            .consumeWindowInsets(padding)
            .centeredContentWidth()
        if (state.exams == null && state.isLoadingExams) {
            CenteredLoadingIndicator(contentModifier)
        } else {
            RefreshableContent(
                isRefreshing = state.isLoadingExams,
                onRefresh = onRefresh,
                modifier = contentModifier,
            ) {
                val now = Instant.now()
                val zone = ZoneId.systemDefault()
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (exams.isEmpty()) {
                        item { EmptyState(R.string.exam_schedule_empty, Modifier.fillParentMaxSize()) }
                    }
                    items(exams) { exam -> ExamCard(exam, now, zone) }
                }
            }
        }
    }

    if (showFilter) {
        ExamScheduleFilterSheet(
            state = state,
            snackbarHost = snackbarHost,
            onDismiss = { showFilter = false },
            onApply = {
                showFilter = false
                onRefresh()
            },
            onRefreshSemesters = onRefreshSemesters,
            onSelectSemester = onSelectSemester,
            onSelectType = onSelectType,
        )
    }

    if (showPermissionDeniedDialog) {
        CalendarPermissionDeniedDialog(
            snackbarHost = snackbarHost,
            onDismiss = { showPermissionDeniedDialog = false },
        )
    }
}
