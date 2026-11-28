package com.zhelearn.csustplanet.ui.features.chaoxing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.CenteredLoadingIndicator
import com.zhelearn.csustplanet.ui.components.EmptyState
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.RefreshableContent
import com.zhelearn.csustplanet.ui.components.SnackbarMessage
import com.zhelearn.csustplanet.ui.components.centeredContentWidth
import java.time.Instant

@Composable
internal fun ChaoxingAssignmentsScreen(
    state: ChaoxingAssignmentsUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onErrorShown: () -> Unit,
    onOpenAssignment: (String) -> Unit,
) {
    val snackbarHost = remember { SnackbarHostState() }
    var pendingDetailUrl by rememberSaveable { mutableStateOf<String?>(null) }
    val assignments = state.assignments.orEmpty()

    SnackbarMessage(snackbarHost, state.errorRes, onErrorShown)

    Scaffold(
        topBar = {
            PageTopAppBar(
                title = stringResource(R.string.feature_chaoxing_assignments),
                onBack = onBack,
                subtitle = stringResource(
                    R.string.chaoxing_assignments_count,
                    assignments.size,
                    assignments.count { !it.isCompleted },
                ),
            ) {
                IconButton(onClick = onRefresh, enabled = !state.isLoading) {
                    Icon(Icons.Outlined.Refresh, stringResource(R.string.chaoxing_assignments_refresh))
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        val contentModifier = Modifier.fillMaxSize()
            .padding(padding)
            .consumeWindowInsets(padding)
            .centeredContentWidth()
        if (state.assignments == null && state.isLoading) {
            CenteredLoadingIndicator(contentModifier)
        } else {
            RefreshableContent(
                isRefreshing = state.isLoading,
                onRefresh = onRefresh,
                modifier = contentModifier,
            ) {
                val now = Instant.now()
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (assignments.isEmpty()) {
                        item { EmptyState(R.string.chaoxing_assignments_empty, Modifier.fillParentMaxSize()) }
                    }
                    items(assignments) { assignment ->
                        ChaoxingAssignmentCard(assignment, now) { pendingDetailUrl = assignment.detailUrl }
                    }
                }
            }
        }
    }

    pendingDetailUrl?.let { url ->
        AlertDialog(
            onDismissRequest = { pendingDetailUrl = null },
            title = { Text(stringResource(R.string.chaoxing_submission_notice_title)) },
            text = { Text(stringResource(R.string.chaoxing_submission_notice)) },
            dismissButton = {
                TextButton(onClick = { pendingDetailUrl = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingDetailUrl = null
                    onOpenAssignment(url)
                }) {
                    Text(stringResource(R.string.chaoxing_open_anyway))
                }
            },
        )
    }
}
