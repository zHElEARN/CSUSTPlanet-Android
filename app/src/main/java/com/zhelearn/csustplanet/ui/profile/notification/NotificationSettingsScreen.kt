package com.zhelearn.csustplanet.ui.profile.notification

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.zhelearn.csustplanet.data.notification.NotificationPermissionHelper
import com.zhelearn.csustplanet.data.notification.ScheduleNotificationUiSnapshot
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.centeredContentWidth
import kotlinx.coroutines.launch

@Composable
internal fun NotificationSettingsScreen(
    state: ScheduleNotificationUiSnapshot,
    onRefreshPermissions: () -> Unit,
    onMarkNotificationPermissionRequested: () -> Unit,
    onOpenScheduleNotifications: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val openSettingsError = stringResource(R.string.notification_open_settings_error)
    var rationaleRevision by remember { mutableIntStateOf(0) }

    LifecycleResumeEffect(Unit) {
        rationaleRevision++
        onRefreshPermissions()
        onPauseOrDispose {}
    }

    fun showOpenError() {
        scope.launch { snackbarHostState.showSnackbar(openSettingsError) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        rationaleRevision++
        onRefreshPermissions()
    }

    val permissions = state.permissions
    val canRequestRuntimeNotification = remember(
        permissions.notificationGranted,
        state.notificationPermissionRequested,
        rationaleRevision,
    ) {
        !permissions.notificationGranted &&
            NotificationPermissionHelper.requiresRuntimeNotificationPermission() &&
            (!state.notificationPermissionRequested || NotificationPermissionHelper.shouldShowNotificationRationale(context))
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

                                if (NotificationPermissionHelper.requiresExactAlarmPermission()) {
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

                                if (NotificationPermissionHelper.requiresExactAlarmPermission()) {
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
                            }
                        }
                        Text(
                            text = stringResource(
                                if (NotificationPermissionHelper.requiresExactAlarmPermission()) {
                                    R.string.notification_permissions_footer
                                } else {
                                    R.string.notification_permissions_footer_no_exact_alarm
                                },
                            ),
                            modifier = Modifier.padding(horizontal = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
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
