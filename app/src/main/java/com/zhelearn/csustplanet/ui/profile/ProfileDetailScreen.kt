package com.zhelearn.csustplanet.ui.profile

import android.content.ClipData
import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.EmptyState
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.RefreshableContent
import com.zhelearn.csustplanet.ui.components.SnackbarMessage
import com.zhelearn.csustplanet.ui.components.LabelValueRow
import com.zhelearn.csustplanet.ui.components.centeredContentWidth
import kotlinx.coroutines.launch

@Composable
internal fun ProfileDetailScreen(
    state: ProfileDetailState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRefreshSso: () -> Unit,
    onRefreshEducation: () -> Unit,
    onRefreshMooc: () -> Unit,
    onErrorShown: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    SnackbarMessage(snackbar, state.error, onErrorShown)
    Scaffold(topBar = { PageTopAppBar(stringResource(R.string.profile_detail_title), onBack) },
        snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        RefreshableContent(state.refreshing, onRefresh, Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).centeredContentWidth()) {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item {
                    val value = state.sso
                    ProfileDetailSection(R.string.profile_detail_sso, state.loadingSso, onRefreshSso, R.string.profile_detail_sso_empty,
                        value?.let { listOf(
                            R.string.profile_detail_category to it.categoryName,
                            R.string.profile_detail_account to it.userAccount,
                            R.string.profile_detail_username to it.userName,
                            R.string.profile_detail_phone to it.phone,
                            R.string.profile_detail_email to (it.email ?: stringResource(R.string.profile_detail_unset)),
                            R.string.profile_detail_sso_department to it.deptName,
                        ) })
                }
                item {
                    val value = state.education
                    ProfileDetailSection(R.string.profile_detail_edu, state.loadingEducation, onRefreshEducation, R.string.profile_detail_edu_empty,
                        value?.let { listOf(
                            R.string.profile_detail_department to it.department,
                            R.string.profile_detail_major to it.major,
                            R.string.profile_detail_education_system to it.educationSystem,
                            R.string.profile_detail_class to it.className,
                            R.string.profile_detail_student_id to it.studentId,
                            R.string.profile_detail_name to it.name,
                            R.string.profile_detail_gender to it.gender,
                            R.string.profile_detail_ethnicity to it.ethnicity,
                        ) })
                }
                item {
                    val value = state.mooc
                    ProfileDetailSection(R.string.profile_detail_mooc, state.loadingMooc, onRefreshMooc, R.string.profile_detail_mooc_empty,
                        value?.let { listOf(
                            R.string.profile_detail_name to it.name,
                            R.string.profile_detail_last_login to it.lastLoginTime,
                            R.string.profile_detail_online_time to it.totalOnlineTime,
                            R.string.profile_detail_login_count to it.loginCount.toString(),
                        ) })
                }
            }
        }
    }
}

@Composable
private fun ProfileDetailSection(@StringRes title: Int, loading: Boolean, onRefresh: () -> Unit,
    @StringRes empty: Int, rows: List<Pair<Int, String>>?) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(title), Modifier.weight(1f), color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleMedium)
            if (loading) CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), strokeWidth = 2.dp)
            else IconButton(onClick = onRefresh) {
                Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.profile_detail_refresh, stringResource(title)))
            }
        }
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.fillMaxWidth()) {
                if (rows == null) EmptyState(empty, Modifier.fillMaxWidth().padding(vertical = 16.dp))
                else rows.forEachIndexed { index, (label, value) ->
                    if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    ProfileDetailRow(label, value)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProfileDetailRow(@StringRes labelRes: Int, value: String) {
    val label = stringResource(labelRes)
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        Box(Modifier.fillMaxWidth().combinedClickable(onClick = {}, onLongClick = { menuOpen = true })
            .padding(horizontal = 16.dp, vertical = 14.dp)) {
            LabelValueRow(label, value, labelWeight = 1f, valueWeight = 1.5f, valueTextAlign = androidx.compose.ui.text.style.TextAlign.Start)
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.profile_detail_copy_value)) }, onClick = {
                scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, value))) }
                menuOpen = false
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.profile_detail_copy_row)) }, onClick = {
                scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, "$label: $value"))) }
                menuOpen = false
            })
        }
    }
}
