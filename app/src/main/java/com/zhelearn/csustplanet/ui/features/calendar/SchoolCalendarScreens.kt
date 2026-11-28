package com.zhelearn.csustplanet.ui.features.calendar

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.*

@Composable
internal fun SchoolCalendarListScreen(state: CalendarListState, onBack: () -> Unit, refresh: () -> Unit, clearError: () -> Unit, open: (String) -> Unit) {
    val host = remember { SnackbarHostState() }
    SnackbarMessage(host, state.error, clearError)
    Scaffold(topBar = {
        PageTopAppBar(stringResource(R.string.school_calendar_list_title), onBack) {
            IconButton(onClick = refresh, enabled = !state.loading) {
                Icon(Icons.Outlined.Refresh, stringResource(R.string.school_calendar_query))
            }
        }
    }, snackbarHost = { SnackbarHost(host) }) { padding ->
        val modifier = Modifier.fillMaxSize()
            .padding(padding)
            .consumeWindowInsets(padding)
            .centeredContentWidth()
        if (state.calendars.isEmpty() && state.loading) CenteredLoadingIndicator(modifier)
        else RefreshableContent(state.loading, refresh, modifier) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (state.calendars.isEmpty()) item {
                    EmptyState(stringResource(R.string.school_calendar_list_empty), stringResource(R.string.school_calendar_list_empty_description), Modifier.fillParentMaxSize())
                }
                items(state.calendars, key = { it.semesterCode }) { calendar ->
                    Card(onClick = { open(calendar.semesterCode) }, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(calendar.title, style = MaterialTheme.typography.titleMedium)
                                Text(calendar.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SchoolCalendarDetailScreen(semester: String, state: CalendarDetailState, onBack: () -> Unit, clearError: () -> Unit) {
    val host = remember { SnackbarHostState() }
    SnackbarMessage(host, state.error, clearError)
    Scaffold(topBar = {
        PageTopAppBar(stringResource(R.string.school_calendar_detail_title, semester), onBack, state.config?.subtitle)
    }, snackbarHost = { SnackbarHost(host) }) { padding ->
        val modifier = Modifier.fillMaxSize()
            .padding(padding)
            .consumeWindowInsets(padding)
            .centeredContentWidth()
        val config = state.config
        if (config == null) {
            if (state.loading) CenteredLoadingIndicator(modifier)
            else EmptyState(R.string.school_calendar_no_data, modifier)
        } else {
            androidx.compose.foundation.lazy.LazyColumn(modifier, contentPadding = PaddingValues(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item {
                    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.Event, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(stringResource(R.string.school_calendar_overview), style = MaterialTheme.typography.titleMedium)
                            }
                            HorizontalDivider()
                            Text(stringResource(R.string.school_calendar_semester, config.subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                            Text(stringResource(R.string.school_calendar_period, config.semesterStart.take(10), config.semesterEnd.take(10)), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.school_calendar_details), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.school_calendar_hide_notes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item { state.table?.let { CalendarTableView(it, Modifier.padding(horizontal = 16.dp).padding(bottom = 20.dp)) } }
            }
        }
    }
}
