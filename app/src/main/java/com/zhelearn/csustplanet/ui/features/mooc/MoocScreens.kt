package com.zhelearn.csustplanet.ui.features.mooc

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.zhelearn.csustkit.ConnectionMode
import com.zhelearn.csustkit.SessionCookie
import com.zhelearn.csustkit.SessionInitException
import com.zhelearn.csustkit.WebVpnException
import com.zhelearn.csustkit.webvpnEncryptUrl
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.mooc.*
import com.zhelearn.csustplanet.ui.components.*
import com.zhelearn.csustplanet.ui.components.webview.*
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
private fun <T> ListFrame(title: String, subtitle: String, state: MoocState<T>, onBack: () -> Unit, refresh: () -> Unit, clear: () -> Unit, content: @Composable () -> Unit) {
    val host = remember { SnackbarHostState() }
    SnackbarMessage(host, state.error, clear)
    Scaffold(topBar = { PageTopAppBar(title, onBack, subtitle) {
        if (state.loading) CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), strokeWidth = 2.dp)
        else IconButton(onClick = refresh) { Icon(Icons.Outlined.Refresh, stringResource(R.string.mooc_query)) }
    } }, snackbarHost = { SnackbarHost(host) }) { padding ->
        val modifier = Modifier.fillMaxSize()
            .padding(padding)
            .consumeWindowInsets(padding)
            .centeredContentWidth()
        if (state.data == null && state.loading) CenteredLoadingIndicator(modifier)
        else RefreshableContent(state.loading, refresh, modifier) { content() }
    }
}

@Composable
internal fun CoursesScreen(state: MoocState<List<CourseRecord>>, onBack: () -> Unit, refresh: () -> Unit, clear: () -> Unit, onSearch: (String) -> Unit, open: (CourseRecord) -> Unit) {
    val query = state.searchText
    val courses = state.data.orEmpty()
    val filtered = state.filteredCourses()
    ListFrame(stringResource(R.string.mooc_courses_title), stringResource(R.string.mooc_courses_count, courses.size), state, onBack, refresh, clear) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { SearchField(query, onSearch, stringResource(R.string.mooc_search), Modifier.fillMaxWidth()) }
            if (filtered.isEmpty()) item {
                if (query.isEmpty()) EmptyState(stringResource(R.string.mooc_courses_empty), stringResource(R.string.mooc_courses_empty_description), Modifier.fillParentMaxWidth().height(240.dp))
                else EmptyState(stringResource(R.string.mooc_search_empty_title), stringResource(R.string.mooc_search_empty_description, query), Modifier.fillParentMaxWidth().height(240.dp))
            }
            items(filtered, key = { it.id }) { course ->
                Card(onClick = { open(course) }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(course.name, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                            if (course.teacher != null && course.department != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    CourseMeta(Icons.Outlined.Person, course.teacher, Color(0xFF7C4DCC))
                                    CourseMeta(Icons.Outlined.AccountBalance, course.department, Color(0xFF278447))
                                }
                            }
                        }
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseMeta(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = color)
        Text(value, style = MaterialTheme.typography.bodySmall, maxLines = 1)
    }
}

@Composable
internal fun AssignmentsScreen(state: MoocState<List<AssignmentGroup>>, onBack: () -> Unit, refresh: () -> Unit, clear: () -> Unit, open: (String) -> Unit) {
    val groups = state.data.orEmpty()
    val now = System.currentTimeMillis()
    val count = groups.sumOf { group -> assignmentPresentation(group.assignments, now).submittable.size }
    ListFrame(stringResource(R.string.mooc_assignments_title), stringResource(R.string.mooc_submittable_count, count), state, onBack, refresh, clear) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (groups.isEmpty()) item { EmptyState(stringResource(R.string.mooc_assignments_list_empty), stringResource(R.string.mooc_assignments_empty_description), Modifier.fillParentMaxSize()) }
            items(groups, key = { it.course.id }) { group ->
                AssignmentSection(assignmentPresentation(group.assignments, now), group.course.name, now, openCourse = { open(group.course.id) })
            }
        }
    }
}

@Composable
internal fun CourseDetailScreen(course: CourseRecord, state: MoocState<List<MoocAssignmentRecord>>, onBack: () -> Unit, refresh: () -> Unit, clear: () -> Unit, open: () -> Unit) {
    val host = remember { SnackbarHostState() }
    SnackbarMessage(host, state.error, clear)
    Scaffold(topBar = { PageTopAppBar(course.name, onBack, course.teacher?.let { stringResource(R.string.mooc_teacher_subtitle, it) }) }, snackbarHost = { SnackbarHost(host) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .centeredContentWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { CourseInfoSection(course, open) }
            item {
                val now = System.currentTimeMillis()
                AssignmentSection(assignmentPresentation(state.data.orEmpty(), now), stringResource(R.string.mooc_assignments_title), now, loading = state.loading, refresh = refresh, showEmpty = true)
            }
        }
    }
}

@Composable
internal fun CoursePageScreen(id: String, mode: ConnectionMode, exportCookies: suspend () -> List<SessionCookie>, onBack: () -> Unit) {
    val controller = remember { WebViewController() }
    val url = remember(id, mode) {
        val original = "http://pt.csust.edu.cn/meol/jpk/course/layout/newpage/index.jsp?courseId=${id}"
        try { (if (mode == ConnectionMode.WEB_VPN) webvpnEncryptUrl(original) else original).toUri() }
        catch (_: WebVpnException) { null }
    }
    Scaffold(topBar = { PageTopAppBar(stringResource(R.string.mooc_course_page), onBack) { WebViewControlsToolbar(controller) } }) { padding ->
        val modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
        if (url == null) EmptyState(stringResource(R.string.mooc_course_page_error), stringResource(R.string.mooc_course_url_invalid), modifier)
        else WebView(url = url, controller = controller, loadCookies = {
            try { exportCookies().map { WebViewCookie(it.origin, it.setCookie) } } catch (e: SessionInitException) { throw IOException("Could not read the current session", e) }
        }, modifier = modifier)
    }
}
