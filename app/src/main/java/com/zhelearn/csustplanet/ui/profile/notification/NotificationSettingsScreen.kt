package com.zhelearn.csustplanet.ui.profile.notification

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.notification.CourseLiveUpdateUiSnapshot
import com.zhelearn.csustplanet.data.notification.EnableCourseLiveUpdateResult
import com.zhelearn.csustplanet.data.notification.NotificationPermissionHelper
import com.zhelearn.csustplanet.data.notification.ScheduleNotificationUiSnapshot
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.centeredContentWidth
import kotlinx.coroutines.launch

@Composable
internal fun NotificationSettingsScreen(
    state: ScheduleNotificationUiSnapshot,
    liveUpdateState: CourseLiveUpdateUiSnapshot,
    onRefreshPermissions: () -> Unit,
    onMarkNotificationPermissionRequested: () -> Unit,
    onSetLiveUpdateEnabled: suspend (Boolean) -> EnableCourseLiveUpdateResult,
    onOpenScheduleNotifications: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val openSettingsError = stringResource(R.string.notification_open_settings_error)
    var rationaleRevision by remember { mutableIntStateOf(0) }
    var isUpdatingLiveUpdate by remember { mutableStateOf(false) }
    var showLiveUpdateNotificationDeniedDialog by rememberSaveable { mutableStateOf(false) }
    var showLiveUpdateExactAlarmDeniedDialog by rememberSaveable { mutableStateOf(false) }
    var showLiveUpdatePromotedFallbackDialog by rememberSaveable { mutableStateOf(false) }
    var showLiveUpdateBackgroundGuideDialog by rememberSaveable { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        rationaleRevision++
        onRefreshPermissions()
        onPauseOrDispose {}
    }

    fun showOpenError() {
        scope.launch { snackbarHostState.showSnackbar(openSettingsError) }
    }

    fun handleLiveUpdateEnableResult(result: EnableCourseLiveUpdateResult, enableRequested: Boolean) {
        when (result) {
            EnableCourseLiveUpdateResult.Success -> {
                if (enableRequested) {
                    showLiveUpdateBackgroundGuideDialog = true
                }
            }
            EnableCourseLiveUpdateResult.SuccessWithoutPromoted -> {
                if (enableRequested) {
                    showLiveUpdatePromotedFallbackDialog = true
                }
            }
            EnableCourseLiveUpdateResult.NeedNotificationPermission -> {
                showLiveUpdateNotificationDeniedDialog = true
            }
            EnableCourseLiveUpdateResult.NeedExactAlarmPermission -> {
                showLiveUpdateExactAlarmDeniedDialog = true
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        rationaleRevision++
        onRefreshPermissions()
    }

    val liveUpdatePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        rationaleRevision++
        scope.launch {
            isUpdatingLiveUpdate = true
            try {
                if (granted) {
                    val result = onSetLiveUpdateEnabled(true)
                    handleLiveUpdateEnableResult(result, enableRequested = true)
                } else {
                    onRefreshPermissions()
                    showLiveUpdateNotificationDeniedDialog = true
                }
            } finally {
                isUpdatingLiveUpdate = false
            }
        }
    }

    fun onLiveUpdateSwitchChange(enabled: Boolean) {
        if (isUpdatingLiveUpdate || enabled == liveUpdateState.isEnabled) return
        if (!enabled) {
            scope.launch {
                isUpdatingLiveUpdate = true
                try {
                    onSetLiveUpdateEnabled(false)
                } finally {
                    isUpdatingLiveUpdate = false
                }
            }
            return
        }

        if (!NotificationPermissionHelper.isNotificationGranted(context) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            isUpdatingLiveUpdate = true
            onMarkNotificationPermissionRequested()
            liveUpdatePermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }

        scope.launch {
            isUpdatingLiveUpdate = true
            try {
                val result = onSetLiveUpdateEnabled(true)
                handleLiveUpdateEnableResult(result, enableRequested = true)
            } finally {
                isUpdatingLiveUpdate = false
            }
        }
    }

    val permissions = liveUpdateState.permissions
    val requiresExactAlarm = NotificationPermissionHelper.requiresExactAlarmPermission()
    val requiresPromoted = NotificationPermissionHelper.requiresPromotedNotificationPermission()
    val canRequestRuntimeNotification = remember(
        permissions.notificationGranted,
        state.notificationPermissionRequested,
        rationaleRevision,
    ) {
        !permissions.notificationGranted &&
            NotificationPermissionHelper.requiresRuntimeNotificationPermission() &&
            (!state.notificationPermissionRequested || NotificationPermissionHelper.shouldShowNotificationRationale(context))
    }

    if (showLiveUpdateNotificationDeniedDialog) {
        AlertDialog(
            onDismissRequest = { showLiveUpdateNotificationDeniedDialog = false },
            title = { Text(stringResource(R.string.schedule_notification_permission_denied_title)) },
            text = { Text(stringResource(R.string.course_live_update_permission_denied_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLiveUpdateNotificationDeniedDialog = false
                        if (!NotificationPermissionHelper.openAppNotificationSettings(context)) {
                            showOpenError()
                        }
                    },
                ) {
                    Text(stringResource(R.string.schedule_notification_go_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLiveUpdateNotificationDeniedDialog = false }) {
                    Text(stringResource(R.string.schedule_notification_cancel))
                }
            },
        )
    }

    if (showLiveUpdateExactAlarmDeniedDialog) {
        AlertDialog(
            onDismissRequest = { showLiveUpdateExactAlarmDeniedDialog = false },
            title = { Text(stringResource(R.string.schedule_notification_exact_alarm_denied_title)) },
            text = { Text(stringResource(R.string.course_live_update_exact_alarm_denied_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLiveUpdateExactAlarmDeniedDialog = false
                        if (!NotificationPermissionHelper.openExactAlarmSettings(context)) {
                            showOpenError()
                        }
                    },
                ) {
                    Text(stringResource(R.string.schedule_notification_go_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLiveUpdateExactAlarmDeniedDialog = false }) {
                    Text(stringResource(R.string.schedule_notification_cancel))
                }
            },
        )
    }

    if (showLiveUpdatePromotedFallbackDialog) {
        AlertDialog(
            onDismissRequest = { showLiveUpdatePromotedFallbackDialog = false },
            title = { Text(stringResource(R.string.course_live_update_promoted_fallback_title)) },
            text = { Text(stringResource(R.string.course_live_update_promoted_fallback_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLiveUpdatePromotedFallbackDialog = false
                        if (!NotificationPermissionHelper.openPromotedNotificationSettings(context)) {
                            showOpenError()
                        }
                    },
                ) {
                    Text(stringResource(R.string.schedule_notification_go_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLiveUpdatePromotedFallbackDialog = false }) {
                    Text(stringResource(R.string.schedule_notification_background_guide_ok))
                }
            },
        )
    }

    if (showLiveUpdateBackgroundGuideDialog) {
        AlertDialog(
            onDismissRequest = { showLiveUpdateBackgroundGuideDialog = false },
            title = { Text(stringResource(R.string.schedule_notification_background_guide_title)) },
            text = { Text(stringResource(R.string.course_live_update_background_guide_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLiveUpdateBackgroundGuideDialog = false
                        if (!NotificationPermissionHelper.openAppDetailsSettings(context)) {
                            showOpenError()
                        }
                    },
                ) {
                    Text(stringResource(R.string.notification_open_app_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLiveUpdateBackgroundGuideDialog = false }) {
                    Text(stringResource(R.string.schedule_notification_background_guide_ok))
                }
            },
        )
    }

    Scaffold(
        topBar = { PageTopAppBar(stringResource(R.string.notification_settings_title), onBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .centeredContentWidth(),
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "permissions") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeading(stringResource(R.string.notification_section_permissions))
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Column {
                                ListItem(
                                    content = { Text(stringResource(R.string.notification_permission_title)) },
                                    leadingContent = { Icon(Icons.Outlined.Notifications, contentDescription = null) },
                                    trailingContent = {
                                        Text(
                                            text = stringResource(
                                                if (permissions.notificationGranted) R.string.notification_permission_granted
                                                else R.string.notification_permission_denied,
                                            ),
                                            color = if (permissions.notificationGranted) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                )

                                if (requiresExactAlarm) {
                                    HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp))
                                    ListItem(
                                        content = { Text(stringResource(R.string.notification_exact_alarm_title)) },
                                        leadingContent = { Icon(Icons.Outlined.Alarm, contentDescription = null) },
                                        trailingContent = {
                                            Text(
                                                text = stringResource(
                                                    if (permissions.exactAlarmGranted) R.string.notification_exact_alarm_granted
                                                    else R.string.notification_exact_alarm_denied,
                                                ),
                                                color = if (permissions.exactAlarmGranted) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.error,
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                        },
                                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    )
                                }

                                if (requiresPromoted) {
                                    HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp))
                                    ListItem(
                                        content = { Text(stringResource(R.string.notification_promoted_title)) },
                                        leadingContent = { Icon(Icons.Outlined.NotificationsActive, contentDescription = null) },
                                        trailingContent = {
                                            Text(
                                                text = stringResource(
                                                    if (permissions.promotedNotificationGranted) R.string.notification_permission_granted
                                                    else R.string.notification_exact_alarm_denied,
                                                ),
                                                color = if (permissions.promotedNotificationGranted) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.error,
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                        },
                                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Column {
                                ListItem(
                                    content = {
                                        Text(
                                            stringResource(
                                                when {
                                                    permissions.notificationGranted -> R.string.notification_permission_open_settings_manage
                                                    canRequestRuntimeNotification -> R.string.notification_permission_request
                                                    else -> R.string.notification_permission_open_settings_enable
                                                },
                                            ),
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    },
                                    trailingContent = {
                                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
                                    },
                                    modifier = Modifier.clickable(role = Role.Button) {
                                        if (canRequestRuntimeNotification && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            onMarkNotificationPermissionRequested()
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else if (!NotificationPermissionHelper.openAppNotificationSettings(context)) {
                                            showOpenError()
                                        }
                                    },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                )

                                if (requiresExactAlarm) {
                                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                    ListItem(
                                        content = {
                                            Text(
                                                stringResource(
                                                    if (permissions.exactAlarmGranted) R.string.notification_exact_alarm_open_settings_manage
                                                    else R.string.notification_exact_alarm_open_settings_enable,
                                                ),
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        },
                                        trailingContent = {
                                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
                                        },
                                        modifier = Modifier.clickable(role = Role.Button) {
                                            if (!NotificationPermissionHelper.openExactAlarmSettings(context)) {
                                                showOpenError()
                                            }
                                        },
                                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    )
                                }

                                if (requiresPromoted) {
                                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                    ListItem(
                                        content = {
                                            Text(
                                                stringResource(
                                                    if (permissions.promotedNotificationGranted) R.string.notification_promoted_open_settings_manage
                                                    else R.string.notification_promoted_open_settings_enable,
                                                ),
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        },
                                        trailingContent = {
                                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
                                        },
                                        modifier = Modifier.clickable(role = Role.Button) {
                                            if (!NotificationPermissionHelper.openPromotedNotificationSettings(context)) {
                                                showOpenError()
                                            }
                                        },
                                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    )
                                }
                            }
                        }
                        Text(
                            text = stringResource(
                                when {
                                    requiresPromoted -> R.string.notification_permissions_footer_promoted
                                    requiresExactAlarm -> R.string.notification_permissions_footer
                                    else -> R.string.notification_permissions_footer_no_exact_alarm
                                },
                            ),
                            modifier = Modifier.padding(horizontal = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item(key = "live_update") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeading(stringResource(R.string.notification_promoted_title))
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = liveUpdateState.isEnabled,
                                    enabled = !isUpdatingLiveUpdate,
                                    role = Role.Switch,
                                    onValueChange = ::onLiveUpdateSwitchChange,
                                )
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.course_live_update_title),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Switch(
                                checked = liveUpdateState.isEnabled,
                                onCheckedChange = null,
                                enabled = !isUpdatingLiveUpdate,
                            )
                        }
                    }
                    Text(
                        text = stringResource(
                            if (requiresPromoted) R.string.course_live_update_footer_promoted
                            else R.string.course_live_update_footer_fallback,
                        ),
                        modifier = Modifier.padding(horizontal = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item(key = "schedule") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeading(stringResource(R.string.notification_section_schedule))
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        ListItem(
                            content = { Text(stringResource(R.string.notification_schedule_entry)) },
                            supportingContent = {
                                Text(
                                    stringResource(
                                        if (state.isEnabled) R.string.notification_schedule_enabled
                                        else R.string.notification_schedule_disabled,
                                    ),
                                )
                            },
                            leadingContent = { Icon(Icons.Outlined.Schedule, contentDescription = null) },
                            trailingContent = {
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
                            },
                            modifier = Modifier.clickable(role = Role.Button, onClick = onOpenScheduleNotifications),
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .semantics { heading() },
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleMedium,
    )
}
