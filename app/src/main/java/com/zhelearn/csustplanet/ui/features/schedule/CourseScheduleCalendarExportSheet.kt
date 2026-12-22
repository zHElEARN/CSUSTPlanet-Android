package com.zhelearn.csustplanet.ui.features.schedule

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.calendar.SystemCalendarPermissions
import com.zhelearn.csustplanet.data.notification.NotificationPermissionHelper
import com.zhelearn.csustplanet.data.notification.ReminderLeadTime
import com.zhelearn.csustplanet.ui.profile.notification.ReminderLeadTimeCustomDialog
import com.zhelearn.csustplanet.ui.profile.notification.ReminderLeadTimeSelectorRow
import kotlinx.coroutines.launch

private val calendarReminderMaxLeadTime = ReminderLeadTime.days(1)
private val calendarReminderPresets = listOf(
    ReminderLeadTime.atTime,
    ReminderLeadTime.minutes(5),
    ReminderLeadTime.minutes(10),
    ReminderLeadTime.minutes(15),
    ReminderLeadTime.minutes(30),
    ReminderLeadTime.hours(1),
)

private enum class CalendarReminderSlot {
    First,
    Second,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CourseScheduleCalendarExportSheet(
    isExporting: Boolean,
    snackbarHost: SnackbarHostState,
    onDismiss: () -> Unit,
    onExport: (List<Int>) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val openSettingsError = stringResource(R.string.notification_open_settings_error)

    var firstEnabled by rememberSaveable { mutableStateOf(true) }
    var firstMinutes by rememberSaveable { mutableIntStateOf(10) }
    var secondEnabled by rememberSaveable { mutableStateOf(false) }
    var secondMinutes by rememberSaveable { mutableIntStateOf(0) }
    var customPickerSlot by rememberSaveable { mutableStateOf<CalendarReminderSlot?>(null) }
    var showPermissionDeniedDialog by rememberSaveable { mutableStateOf(false) }

    val firstLeadTime = ReminderLeadTime(firstMinutes)
    val secondLeadTime = ReminderLeadTime(secondMinutes)
    val hasDuplicateReminders = firstEnabled && secondEnabled && firstLeadTime == secondLeadTime
    val reminderMinutes = buildList {
        if (firstEnabled) add(firstLeadTime.totalMinutes)
        if (secondEnabled) add(secondLeadTime.totalMinutes)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        if (SystemCalendarPermissions.isGranted(context)) {
            onExport(reminderMinutes)
        } else {
            showPermissionDeniedDialog = true
        }
    }

    val isBusy by rememberUpdatedState(isExporting)
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        confirmValueChange = { !isBusy || it != SheetValue.Hidden },
    )

    ModalBottomSheet(
        onDismissRequest = { if (!isExporting) onDismiss() },
        sheetState = sheetState,
        sheetGesturesEnabled = !isExporting,
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = !isExporting,
            shouldDismissOnClickOutside = !isExporting,
        ),
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.course_schedule_export_calendar),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isExporting,
                    ) {
                        Text(stringResource(R.string.custom_schedule_cancel))
                    }
                    TextButton(
                        onClick = {
                            if (SystemCalendarPermissions.isGranted(context)) {
                                onExport(reminderMinutes)
                            } else {
                                permissionLauncher.launch(SystemCalendarPermissions.required)
                            }
                        },
                        enabled = !hasDuplicateReminders && !isExporting,
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text(stringResource(R.string.custom_schedule_submit_add))
                        }
                    }
                }

                CalendarReminderSection(
                    sectionTitle = stringResource(R.string.course_schedule_calendar_reminder_section),
                    toggleLabel = stringResource(R.string.course_schedule_calendar_reminder_toggle),
                    timeLabel = stringResource(R.string.course_schedule_calendar_reminder_time),
                    footerText = stringResource(R.string.course_schedule_calendar_reminder_footer),
                    enabled = firstEnabled,
                    leadTime = firstLeadTime,
                    controlsEnabled = !isExporting,
                    onToggle = { firstEnabled = it },
                    onSelectLeadTime = { firstMinutes = it.totalMinutes },
                    onOpenCustomPicker = { customPickerSlot = CalendarReminderSlot.First },
                )

                CalendarReminderSection(
                    sectionTitle = stringResource(R.string.course_schedule_calendar_extra_reminder_section),
                    toggleLabel = stringResource(R.string.course_schedule_calendar_extra_reminder_toggle),
                    timeLabel = stringResource(R.string.course_schedule_calendar_extra_reminder_time),
                    footerText = stringResource(R.string.course_schedule_calendar_extra_reminder_footer),
                    enabled = secondEnabled,
                    leadTime = secondLeadTime,
                    controlsEnabled = !isExporting,
                    onToggle = { secondEnabled = it },
                    onSelectLeadTime = { secondMinutes = it.totalMinutes },
                    onOpenCustomPicker = { customPickerSlot = CalendarReminderSlot.Second },
                )

                if (hasDuplicateReminders) {
                    Text(
                        text = stringResource(R.string.course_schedule_calendar_duplicate_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            SnackbarHost(snackbarHost, Modifier.align(Alignment.BottomCenter))
        }
    }

    customPickerSlot?.let { slot ->
        val initialValue = when (slot) {
            CalendarReminderSlot.First -> firstLeadTime
            CalendarReminderSlot.Second -> secondLeadTime
        }
        ReminderLeadTimeCustomDialog(
            initialValue = initialValue,
            maxLeadTime = calendarReminderMaxLeadTime,
            zeroLabelRes = R.string.course_schedule_calendar_at_event_time,
            onConfirm = { selected ->
                when (slot) {
                    CalendarReminderSlot.First -> firstMinutes = selected.totalMinutes
                    CalendarReminderSlot.Second -> secondMinutes = selected.totalMinutes
                }
                customPickerSlot = null
            },
            onDismiss = { customPickerSlot = null },
        )
    }

    if (showPermissionDeniedDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDeniedDialog = false },
            title = { Text(stringResource(R.string.course_schedule_calendar_permission_denied_title)) },
            text = { Text(stringResource(R.string.course_schedule_calendar_permission_denied_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPermissionDeniedDialog = false
                        if (!NotificationPermissionHelper.openAppDetailsSettings(context)) {
                            scope.launch { snackbarHost.showSnackbar(openSettingsError) }
                        }
                    },
                ) {
                    Text(stringResource(R.string.schedule_notification_go_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDeniedDialog = false }) {
                    Text(stringResource(R.string.custom_schedule_cancel))
                }
            },
        )
    }
}

@Composable
private fun CalendarReminderSection(
    sectionTitle: String,
    toggleLabel: String,
    timeLabel: String,
    footerText: String,
    enabled: Boolean,
    leadTime: ReminderLeadTime,
    controlsEnabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onSelectLeadTime: (ReminderLeadTime) -> Unit,
    onOpenCustomPicker: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = sectionTitle,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = enabled,
                            enabled = controlsEnabled,
                            role = Role.Switch,
                            onValueChange = onToggle,
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = toggleLabel,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Switch(
                        checked = enabled,
                        onCheckedChange = null,
                        enabled = controlsEnabled,
                    )
                }

                AnimatedVisibility(visible = enabled) {
                    Column {
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        ReminderLeadTimeSelectorRow(
                            label = timeLabel,
                            leadTime = leadTime,
                            presets = calendarReminderPresets,
                            onSelectLeadTime = onSelectLeadTime,
                            onOpenCustomPicker = onOpenCustomPicker,
                            enabled = controlsEnabled,
                            zeroLabelRes = R.string.course_schedule_calendar_at_event_time,
                        )
                    }
                }
            }
        }
        Text(
            text = footerText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}
