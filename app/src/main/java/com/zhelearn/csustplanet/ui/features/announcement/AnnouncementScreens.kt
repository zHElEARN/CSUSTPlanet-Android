package com.zhelearn.csustplanet.ui.features.announcement

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mikepenz.markdown.m3.Markdown
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.features.overview.AnnouncementOverviewState
import com.zhelearn.csustplanet.data.announcement.Announcement
import com.zhelearn.csustplanet.ui.components.*
import java.time.Instant
import java.util.Locale

@Composable
internal fun AnnouncementOverviewCard(state: AnnouncementOverviewState, onOpen: () -> Unit, onMarkRead: () -> Unit) {
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.announcement_title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (state.announcements != null && state.unreadCount > 0) {
                    Badge { Text(state.unreadCount.toString()) }
                    TextButton(onClick = onMarkRead) { Text(stringResource(R.string.announcement_mark_read)) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (state.announcements == null && state.loading) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.weight(1f))
                } else {
                    if (state.unreadCount > 0) Icon(Icons.Outlined.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(if (state.announcements == null) stringResource(R.string.announcement_unavailable)
                    else if (state.unreadCount > 0) stringResource(R.string.announcement_unread_count, state.unreadCount)
                    else stringResource(R.string.announcement_no_unread), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                }
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
            }
        }
    }
}

@Composable
internal fun AnnouncementListScreen(state: AnnouncementListState, onBack: () -> Unit, onRefresh: () -> Unit, onClearError: () -> Unit) {
    val host = remember { SnackbarHostState() }
    SnackbarMessage(host, state.error, onClearError)
    Scaffold(topBar = {
        PageTopAppBar(stringResource(R.string.announcement_title), onBack, stringResource(R.string.announcement_total, state.announcements?.size ?: 0))
    }, snackbarHost = { SnackbarHost(host) }) { padding ->
        val modifier = Modifier.fillMaxSize()
            .padding(padding)
            .consumeWindowInsets(padding)
            .centeredContentWidth()
        if (state.announcements == null && state.loading) CenteredLoadingIndicator(modifier)
        else RefreshableContent(state.loading, onRefresh, modifier) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (state.sorted.isEmpty()) item {
                    EmptyState(stringResource(R.string.announcement_empty), stringResource(R.string.announcement_empty_description), Icons.Outlined.Campaign, Modifier.fillParentMaxSize())
                }
                items(state.sorted) { item -> AnnouncementCard(item, item.id !in state.readIds) }
            }
        }
    }
}

@Composable
private fun AnnouncementCard(item: Announcement, unread: Boolean) {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.ROOT
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (item.isBanner) Badge { Text(stringResource(R.string.announcement_pinned)) }
                if (unread) Badge { Text(stringResource(R.string.announcement_unread)) }
                Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            if (item.content.isNotEmpty()) {
                HorizontalDivider()
                SelectionContainer { Markdown(item.content, modifier = Modifier.fillMaxWidth(), typography = appMarkdownTypography()) }
            }
            Text(stringResource(R.string.announcement_published, relativeDateText(Instant.ofEpochMilli(item.createdAtMillis), Instant.now(), locale)),
                Modifier.align(Alignment.End), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
