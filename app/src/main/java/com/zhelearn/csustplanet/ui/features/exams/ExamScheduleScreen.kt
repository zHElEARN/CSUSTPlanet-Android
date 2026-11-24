package com.zhelearn.csustplanet.ui.features.exams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zhelearn.csustkit.SemesterType
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.features.FeatureSnackbarMessage
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExamScheduleScreen(
    state: ExamScheduleUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRefreshSemesters: () -> Unit,
    onSelectSemester: (String?) -> Unit,
    onSelectType: (SemesterType?) -> Unit,
    onErrorShown: () -> Unit,
) {
    val exams = state.exams.orEmpty()
    var showFilter by rememberSaveable { mutableStateOf(false) }
    val snackbarHost = remember { SnackbarHostState() }
    FeatureSnackbarMessage(snackbarHost, state.errorRes, onErrorShown)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.feature_exam_schedule))
                        Text(
                            text = stringResource(R.string.exam_schedule_count, exams.size),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.auth_navigate_back),
                        )
                    }
                },
                actions = {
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
                },
            )
        },
        snackbarHost = { if (!showFilter) SnackbarHost(snackbarHost) },
    ) { padding ->
        val contentModifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
        if (state.exams == null && state.isLoadingExams) {
            Box(contentModifier, contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            PullToRefreshBox(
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
                        item {
                            Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = stringResource(R.string.exam_schedule_empty),
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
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
}
