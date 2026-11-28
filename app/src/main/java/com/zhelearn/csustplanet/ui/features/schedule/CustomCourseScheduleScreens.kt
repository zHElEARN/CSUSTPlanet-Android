package com.zhelearn.csustplanet.ui.features.schedule

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.schedule.CustomCourse
import com.zhelearn.csustplanet.data.schedule.CustomCourseSchedule
import com.zhelearn.csustplanet.data.schedule.CustomScheduleInfo
import com.zhelearn.csustplanet.data.schedule.CustomSession
import com.zhelearn.csustplanet.data.schedule.ScheduleSession
import com.zhelearn.csustplanet.ui.components.CenteredLoadingIndicator
import com.zhelearn.csustplanet.ui.components.EmptyState
import com.zhelearn.csustplanet.ui.components.LabelValueRow
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.SnackbarMessage
import com.zhelearn.csustplanet.ui.components.centeredContentWidth
import java.time.LocalDate

@Composable
internal fun CourseScheduleSettingsScreen(
    state: CustomCourseScheduleState,
    onBack: () -> Unit,
    onManage: (String) -> Unit,
    onActivate: (String?) -> Unit,
    onDelete: (String, () -> Unit) -> Unit,
    onCreate: (String, String, LocalDate?, () -> Unit) -> Unit,
    onClearMessage: () -> Unit,
    onClearFieldError: () -> Unit,
) {
    val settings = state.settings
    val snackbar = remember { SnackbarHostState() }
    var addMenu by rememberSaveable { mutableStateOf(false) }
    var importing by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val schoolStartDate = settings?.school?.value?.startDate
    val schedules = state.schedules
    val defaultName = stringResource(R.string.custom_schedule_default_name, schedules.size + 1)
    SnackbarMessage(snackbar, state.message, onClearMessage)
    CustomSchedulePage(
        title = stringResource(R.string.custom_schedule_settings),
        onBack = onBack,
        loading = settings == null,
        snackbar = snackbar.takeIf { importing == null },
        contentModifier = Modifier.centeredContentWidth(),
        actions = {
            Box {
                IconButton(onClick = { addMenu = true }, enabled = settings != null && !state.saving) {
                    Icon(Icons.Outlined.Add, stringResource(R.string.custom_schedule_new))
                }
                DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.custom_schedule_create_empty)) },
                        onClick = {
                            addMenu = false
                            importing = false
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.custom_schedule_import)) },
                        onClick = {
                            addMenu = false
                            importing = true
                        },
                        enabled = schoolStartDate != null,
                    )
                }
            }
        },
    ) {
        if (settings != null) {
            item { ScheduleSectionNote(R.string.custom_schedule_notice) }
            item {
                ListItem(
                    onClick = { onActivate(null) },
                    enabled = !state.saving && settings.currentScheduleId != null,
                    supportingContent = { Text(schoolStartDate ?: stringResource(R.string.course_schedule_empty)) },
                    trailingContent = { CurrentScheduleMark(settings.currentScheduleId == null) },
                ) {
                    Text(stringResource(R.string.custom_schedule_default))
                }
                ScheduleSectionNote(R.string.custom_schedule_default_hint)
                HorizontalDivider()
            }
            item { ScheduleSectionTitle(stringResource(R.string.custom_schedule_list)) }
            if (schedules.isEmpty()) item { ScheduleSectionNote(R.string.custom_schedule_empty) }
            items(schedules, key = { it.id }) { schedule ->
                val isCurrent = schedule.id == settings.currentScheduleId
                ListItem(
                    onClick = { onManage(schedule.id) },
                    enabled = !state.saving,
                    supportingContent = { Text(schedule.startDate) },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CurrentScheduleMark(isCurrent)
                            ScheduleActionsMenu(
                                enabled = !state.saving,
                                actions = buildList {
                                    if (!isCurrent) add(R.string.custom_schedule_activate to { onActivate(schedule.id) })
                                    add(R.string.custom_schedule_delete_schedule to { deleteId = schedule.id })
                                },
                            )
                        }
                    },
                ) {
                    Text(schedule.name)
                }
            }
        }
    }
    importing?.let { mode ->
        CustomScheduleInfoSheet(
            schedule = null,
            defaultName = defaultName,
            schoolStartDate = schoolStartDate,
            importing = mode,
            state = state,
            snackbar = snackbar,
            onClearError = onClearFieldError,
            onDismiss = {
                importing = null
                onClearFieldError()
            },
            onSubmit = { info -> onCreate(info.name, defaultName, info.startDate.takeUnless { mode }) { importing = null } },
        )
    }
    schedules.firstOrNull { it.id == deleteId }?.let { schedule ->
        ScheduleDeleteDialog(
            R.string.custom_schedule_delete_schedule,
            stringResource(R.string.custom_schedule_confirm_delete, schedule.name),
            onDismiss = { deleteId = null },
            onConfirm = {
                deleteId = null
                onDelete(schedule.id) {}
            },
        )
    }
}

@Composable
internal fun CourseScheduleManageScreen(
    schedule: CustomCourseSchedule?,
    courses: List<CustomCourse>,
    state: CustomCourseScheduleState,
    onBack: () -> Unit,
    onCourse: (String) -> Unit,
    onActivate: () -> Unit,
    onDeleteSchedule: (() -> Unit) -> Unit,
    onDeleteCourse: (String) -> Unit,
    onSaveInfo: (CustomScheduleInfo, () -> Unit) -> Unit,
    onAddCourse: (String, String, String, () -> Unit) -> Unit,
    onClearMessage: () -> Unit,
    onClearFieldError: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    var editing by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var deleteSchedule by rememberSaveable { mutableStateOf(false) }
    var deleteCourseId by rememberSaveable { mutableStateOf<String?>(null) }
    SnackbarMessage(snackbar, state.message, onClearMessage)
    CustomSchedulePage(
        title = schedule?.name ?: stringResource(R.string.custom_schedule_list),
        onBack = onBack,
        loading = state.settings == null,
        snackbar = snackbar.takeUnless { editing || adding },
        actions = {
            IconButton(onClick = { adding = true }, enabled = schedule != null && !state.saving) {
                Icon(Icons.Outlined.Add, stringResource(R.string.custom_schedule_add_course))
            }
        },
    ) {
        if (schedule == null) {
            item { EmptyState(R.string.custom_schedule_missing, Modifier.fillMaxWidth()) }
        } else {
            item {
                EditableSectionTitle(R.string.custom_schedule_info, !state.saving) { editing = true }
                ScheduleInfoRow(R.string.custom_schedule_name, schedule.name)
                ScheduleInfoRow(R.string.custom_schedule_start_date, schedule.startDate)
                ScheduleInfoRow(R.string.custom_schedule_total_weeks, stringResource(R.string.custom_schedule_weeks_value, schedule.weekCount))
                ScheduleInfoRow(R.string.custom_schedule_remarks, schedule.remarks.ifEmpty { stringResource(R.string.custom_schedule_no_remarks) })
                HorizontalDivider()
            }
            item { ScheduleSectionTitle(stringResource(R.string.custom_schedule_courses, courses.size)) }
            if (courses.isEmpty()) item { ScheduleSectionNote(R.string.custom_schedule_no_courses) }
            items(courses, key = { it.id }) { course ->
                ListItem(
                    onClick = { onCourse(course.id) },
                    enabled = !state.saving,
                    supportingContent = {
                        val count = stringResource(R.string.custom_schedule_session_count, course.sessions.size)
                        Text(listOfNotNull(course.teacher, course.group, count).filter(String::isNotEmpty).joinToString(" · "))
                    },
                    trailingContent = {
                        ScheduleActionsMenu(
                            !state.saving,
                            listOf(R.string.custom_schedule_delete_course to { deleteCourseId = course.id }),
                        )
                    },
                ) {
                    Text(course.name)
                }
            }
            item {
                val isCurrent = state.settings?.currentScheduleId == schedule.id
                HorizontalDivider()
                ListItem(
                    onClick = onActivate,
                    enabled = !isCurrent && !state.saving,
                    trailingContent = { CurrentScheduleMark(isCurrent) },
                ) {
                    Text(stringResource(if (isCurrent) R.string.custom_schedule_active else R.string.custom_schedule_activate))
                }
                DeleteScheduleButton(R.string.custom_schedule_delete_schedule, !state.saving) { deleteSchedule = true }
            }
        }
    }
    if (schedule != null && editing) {
        CustomScheduleInfoSheet(
            schedule,
            defaultName = "",
            schoolStartDate = null,
            importing = false,
            state,
            snackbar,
            onClearFieldError,
            onDismiss = {
                editing = false
                onClearFieldError()
            },
            onSubmit = { info -> onSaveInfo(info) { editing = false } },
        )
    }
    if (schedule != null && adding) {
        CustomCourseFormSheet(
            null,
            state,
            snackbar,
            onClearFieldError,
            onDismiss = {
                adding = false
                onClearFieldError()
            },
            onSave = { name, teacher, group -> onAddCourse(name, teacher, group) { adding = false } },
        )
    }
    if (schedule != null && deleteSchedule) {
        ScheduleDeleteDialog(
            R.string.custom_schedule_delete_schedule,
            stringResource(R.string.custom_schedule_confirm_delete, schedule.name),
            onDismiss = { deleteSchedule = false },
            onConfirm = {
                deleteSchedule = false
                onDeleteSchedule(onBack)
            },
        )
    }
    courses.firstOrNull { it.id == deleteCourseId }?.let { course ->
        ScheduleDeleteDialog(
            R.string.custom_schedule_delete_course,
            stringResource(R.string.custom_schedule_confirm_delete, course.name),
            onDismiss = { deleteCourseId = null },
            onConfirm = {
                deleteCourseId = null
                onDeleteCourse(course.id)
            },
        )
    }
}

@Composable
internal fun CustomCourseDetailScreen(
    course: CustomCourse?,
    sessions: List<CustomSession>,
    weekCount: Int,
    sectionCount: Int,
    state: CustomCourseScheduleState,
    onBack: () -> Unit,
    onSaveCourse: (String, String, String, () -> Unit) -> Unit,
    onDeleteCourse: (() -> Unit) -> Unit,
    onSaveSession: (String?, ScheduleSession, () -> Unit) -> Unit,
    onDeleteSession: (String) -> Unit,
    onClearMessage: () -> Unit,
    onClearFieldError: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    var editCourse by rememberSaveable { mutableStateOf(false) }
    var editSessionId by rememberSaveable { mutableStateOf<String?>(null) }
    var addSession by rememberSaveable { mutableStateOf(false) }
    var deleteCourse by rememberSaveable { mutableStateOf(false) }
    var deleteSessionId by rememberSaveable { mutableStateOf<String?>(null) }
    val editedSession = sessions.firstOrNull { it.id == editSessionId }
    val sessionFormOpen = addSession || editedSession != null
    SnackbarMessage(snackbar, state.message, onClearMessage)
    CustomSchedulePage(
        title = course?.name ?: stringResource(R.string.custom_schedule_course_info),
        onBack = onBack,
        loading = state.settings == null,
        snackbar = snackbar.takeUnless { editCourse || sessionFormOpen },
        actions = {
            IconButton(onClick = { addSession = true }, enabled = course != null && !state.saving) {
                Icon(Icons.Outlined.Add, stringResource(R.string.custom_schedule_add_session))
            }
        },
    ) {
        if (course == null) {
            item { EmptyState(R.string.custom_schedule_missing, Modifier.fillMaxWidth()) }
        } else {
            item {
                EditableSectionTitle(R.string.custom_schedule_course_info, !state.saving) { editCourse = true }
                val unset = stringResource(R.string.custom_schedule_unset)
                ScheduleInfoRow(R.string.custom_schedule_course_name, course.name)
                ScheduleInfoRow(R.string.custom_schedule_teacher, course.teacher?.ifEmpty { unset } ?: unset)
                ScheduleInfoRow(R.string.custom_schedule_group, course.group?.ifEmpty { unset } ?: unset)
                HorizontalDivider()
            }
            item { ScheduleSectionTitle(stringResource(R.string.custom_schedule_session_list)) }
            if (sessions.isEmpty()) item { ScheduleSectionNote(R.string.custom_schedule_no_sessions) }
            items(sessions, key = { it.id }) { session ->
                CourseSessionRow(
                    session.value,
                    !state.saving,
                    onEdit = { editSessionId = session.id },
                    onDelete = { deleteSessionId = session.id },
                )
            }
            item {
                HorizontalDivider()
                DeleteScheduleButton(R.string.custom_schedule_delete_course, !state.saving) { deleteCourse = true }
            }
        }
    }
    if (course != null && editCourse) {
        CustomCourseFormSheet(
            course,
            state,
            snackbar,
            onClearFieldError,
            onDismiss = {
                editCourse = false
                onClearFieldError()
            },
            onSave = { name, teacher, group -> onSaveCourse(name, teacher, group) { editCourse = false } },
        )
    }
    if (course != null && sessionFormOpen) {
        val close = {
            addSession = false
            editSessionId = null
            onClearFieldError()
        }
        CustomSessionFormSheet(
            editedSession?.value,
            weekCount,
            sectionCount,
            state,
            snackbar,
            onClearFieldError,
            onDismiss = close,
            onSave = { session -> onSaveSession(editedSession?.id, session, close) },
        )
    }
    if (course != null && deleteCourse) {
        ScheduleDeleteDialog(
            R.string.custom_schedule_delete_course,
            stringResource(R.string.custom_schedule_confirm_delete, course.name),
            onDismiss = { deleteCourse = false },
            onConfirm = {
                deleteCourse = false
                onDeleteCourse(onBack)
            },
        )
    }
    deleteSessionId?.let { id ->
        ScheduleDeleteDialog(
            R.string.custom_schedule_delete_session,
            stringResource(R.string.custom_schedule_confirm_delete_session),
            onDismiss = { deleteSessionId = null },
            onConfirm = {
                deleteSessionId = null
                onDeleteSession(id)
            },
        )
    }
}

@Composable
private fun CourseSessionRow(session: ScheduleSession, enabled: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val weeks = if (session.weeks.isEmpty()) stringResource(R.string.custom_schedule_unset_weeks)
    else stringResource(R.string.custom_schedule_weeks_count, session.weeks.size)
    val weekday = customWeekdayText(session.day)
    val sections = stringResource(R.string.schedule_sections, session.start, session.end)
    ListItem(
        onClick = { expanded = !expanded },
        supportingContent = {
            Text(listOfNotNull(session.classroom?.takeIf { it.isNotEmpty() }, weeks).joinToString(" · "))
        },
        trailingContent = {
            ScheduleActionsMenu(enabled, listOf(R.string.custom_schedule_edit to onEdit, R.string.custom_schedule_delete_session to onDelete))
        },
    ) {
        Text(stringResource(R.string.custom_schedule_weekday_sections, weekday, sections))
    }
    if (expanded) {
        val unset = stringResource(R.string.custom_schedule_unset)
        ScheduleInfoRow(R.string.schedule_field_weekday, weekday)
        ScheduleInfoRow(R.string.schedule_field_sections, sections)
        ScheduleInfoRow(R.string.custom_schedule_classroom, session.classroom?.ifEmpty { unset } ?: unset)
        val weekList = if (session.weeks.isEmpty()) unset
        else stringResource(R.string.custom_schedule_weeks_list, session.weeks.joinToString(", "))
        ScheduleInfoRow(R.string.schedule_field_week, weekList)
    }
}

@Composable
private fun CustomSchedulePage(
    title: String,
    onBack: () -> Unit,
    loading: Boolean,
    snackbar: SnackbarHostState?,
    contentModifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit,
    content: LazyListScope.() -> Unit,
) {
    Scaffold(
        topBar = { PageTopAppBar(title, onBack, actions = actions) },
        snackbarHost = { if (snackbar != null) SnackbarHost(snackbar) },
    ) { padding ->
        val modifier = Modifier.fillMaxSize().padding(padding).then(contentModifier)
        if (loading) CenteredLoadingIndicator(modifier)
        else LazyColumn(
            modifier,
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            content = content,
        )
    }
}

@Composable
private fun ScheduleSectionTitle(title: String) {
    Column(Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 4.dp)) {
        ScheduleSectionLabel(title)
    }
}

@Composable
private fun EditableSectionTitle(@StringRes title: Int, enabled: Boolean, onEdit: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { ScheduleSectionLabel(stringResource(title)) }
        TextButton(onClick = onEdit, enabled = enabled) {
            Text(stringResource(R.string.custom_schedule_edit))
        }
    }
}

@Composable
private fun ScheduleSectionLabel(title: String) {
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun ScheduleSectionNote(@StringRes label: Int) {
    Text(
        stringResource(label),
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ScheduleInfoRow(@StringRes label: Int, value: String) {
    LabelValueRow(stringResource(label), value, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
}

@Composable
private fun CurrentScheduleMark(isCurrent: Boolean) {
    if (isCurrent) {
        Icon(Icons.Outlined.Check, stringResource(R.string.custom_schedule_active), tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun ScheduleActionsMenu(enabled: Boolean, actions: List<Pair<Int, () -> Unit>>) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, enabled = enabled) {
            Icon(Icons.Outlined.MoreVert, stringResource(R.string.custom_schedule_more_actions))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            actions.forEach { (label, action) ->
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    onClick = {
                        expanded = false
                        action()
                    },
                )
            }
        }
    }
}

@Composable
private fun DeleteScheduleButton(@StringRes label: Int, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.padding(start = 8.dp)) {
        Text(stringResource(label), color = if (enabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ScheduleDeleteDialog(@StringRes title: Int, message: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.custom_schedule_delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.custom_schedule_cancel)) }
        },
    )
}
