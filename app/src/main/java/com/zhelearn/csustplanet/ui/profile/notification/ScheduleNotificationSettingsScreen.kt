package com.zhelearn.csustplanet.ui.profile.notification

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.notification.EnableScheduleNotificationResult
import com.zhelearn.csustplanet.data.notification.NotificationPermissionHelper
import com.zhelearn.csustplanet.data.notification.ReminderLeadTime
import com.zhelearn.csustplanet.data.notification.ScheduleNotificationRule
import com.zhelearn.csustplanet.data.notification.ScheduleNotificationUiSnapshot
import com.zhelearn.csustplanet.data.schedule.ScheduleEventKind
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.centeredContentWidth
import com.zhelearn.csustplanet.ui.features.schedule.titleRes
import kotlinx.coroutines.launch

@Composable
internal fun ScheduleNotificationSettingsScreen(
    state: ScheduleNotificationUiSnapshot,
    onRefreshPermissions: () -> Unit,
    onMarkNotificationPermissionRequested: () -> Unit,
    onSetEnabled: suspend (Boolean) -> EnableScheduleNotificationResult,
    onSetRule: (ScheduleEventKind, ScheduleNotificationRule) -> Unit,
    onResetRules: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val openSettingsError = stringResource(R.string.notification_open_settings_error)

    var isUpdatingEnablement by remember { mutableStateOf(false) }
    var showNotificationDeniedDialog by rememberSaveable { mutableStateOf(false) }
    var showExactAlarmDeniedDialog by rememberSaveable { mutableStateOf(false) }
    var showBackgroundGuideDialog by rememberSaveable { mutableStateOf(false) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    var customPickerKindName by rememberSaveable { mutableStateOf<String?>(null) }

    LifecycleResumeEffect(Unit) {
        onRefreshPermissions()
        onPauseOrDispose {}
    }

    fun showOpenError() {
        scope.launch { snackbarHostState.showSnackbar(openSettingsError) }
    }

    fun handleEnableResult(result: EnableScheduleNotificationResult, enableRequested: Boolean) {
        when (result) {
            EnableScheduleNotificationResult.Success -> {
                if (enableRequested) {
                    showBackgroundGuideDialog = true
                }
            }
            EnableScheduleNotificationResult.NeedNotificationPermission -> {
                showNotificationDeniedDialog = true
            }
            EnableScheduleNotificationResult.NeedExactAlarmPermission -> {
                showExactAlarmDeniedDialog = true
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        scope.launch {
            isUpdatingEnablement = true
            try {
                if (granted) {
                    val result = onSetEnabled(true)
                    handleEnableResult(result, enableRequested = true)
                } else {
                    onRefreshPermissions()
                    showNotificationDeniedDialog = true
                }
            } finally {
                isUpdatingEnablement = false
            }
        }
    }

    fun onMasterSwitchChange(enabled: Boolean) {
        if (isUpdatingEnablement || enabled == state.isEnabled) return
        if (!enabled) {
            scope.launch {
                isUpdatingEnablement = true
                try {
                    onSetEnabled(false)
                } finally {
                    isUpdatingEnablement = false
                }
            }
            return
        }

        if (!NotificationPermissionHelper.isNotificationGranted(context) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            isUpdatingEnablement = true
            onMarkNotificationPermissionRequested()
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }

        scope.launch {
            isUpdatingEnablement = true
            try {
                val result = onSetEnabled(true)
                handleEnableResult(result, enableRequested = true)
            } finally {
                isUpdatingEnablement = false
            }
        }
    }

    if (showNotificationDeniedDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationDeniedDialog = false },
            title = { Text(stringResource(R.string.schedule_notification_permission_denied_title)) },
            text = { Text(stringResource(R.string.schedule_notification_permission_denied_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNotificationDeniedDialog = false
                        if (!NotificationPermissionHelper.openAppNotificationSettings(context)) {
                            showOpenError()
                        }
                    },
                ) {
                    Text(stringResource(R.string.schedule_notification_go_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showNotificationDeniedDialog = false }) {
                    Text(stringResource(R.string.schedule_notification_cancel))
                }
            },
        )
    }

    if (showExactAlarmDeniedDialog) {
        AlertDialog(
            onDismissRequest = { showExactAlarmDeniedDialog = false },
            title = { Text(stringResource(R.string.schedule_notification_exact_alarm_denied_title)) },
            text = { Text(stringResource(R.string.schedule_notification_exact_alarm_denied_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExactAlarmDeniedDialog = false
                        if (!NotificationPermissionHelper.openExactAlarmSettings(context)) {
                            showOpenError()
                        }
                    },
                ) {
                    Text(stringResource(R.string.schedule_notification_go_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showExactAlarmDeniedDialog = false }) {
                    Text(stringResource(R.string.schedule_notification_cancel))
                }
            },
        )
    }

    if (showBackgroundGuideDialog) {
        AlertDialog(
            onDismissRequest = { showBackgroundGuideDialog = false },
            title = { Text(stringResource(R.string.schedule_notification_background_guide_title)) },
            text = { Text(stringResource(R.string.schedule_notification_background_guide_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBackgroundGuideDialog = false
                        if (!NotificationPermissionHelper.openAppDetailsSettings(context)) {
                            showOpenError()
                        }
                    },
                ) {
                    Text(stringResource(R.string.notification_open_app_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackgroundGuideDialog = false }) {
                    Text(stringResource(R.string.schedule_notification_background_guide_ok))
                }
            },
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.schedule_notification_reset_title)) },
            text = { Text(stringResource(R.string.schedule_notification_reset_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onResetRules()
                    },
                ) {
                    Text(
                        stringResource(R.string.schedule_notification_reset_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.schedule_notification_cancel))
                }
            },
        )
    }

    val customPickerKind = customPickerKindName?.let { name ->
        ScheduleEventKind.entries.firstOrNull { it.name == name }
    }
    if (customPickerKind != null) {
        val currentRule = state.rule(customPickerKind)
        ReminderLeadTimeCustomDialog(
            initialValue = currentRule.leadTime,
            maxLeadTime = ScheduleNotificationRule.maxLeadTime,
            onConfirm = { newLeadTime ->
                customPickerKindName = null
                onSetRule(customPickerKind, currentRule.copy(leadTime = newLeadTime))
            },
            onDismiss = { customPickerKindName = null },
        )
    }

    Scaffold(
        topBar = { PageTopAppBar(stringResource(R.string.schedule_notification_title), onBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .centeredContentWidth(),
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "master") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = state.isEnabled,
                                enabled = !isUpdatingEnablement,
                                role = Role.Switch,
                                onValueChange = ::onMasterSwitchChange,
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.schedule_notification_master_switch),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Switch(
                            checked = state.isEnabled,
                            onCheckedChange = null,
                            enabled = !isUpdatingEnablement,
                        )
                    }
                }
            }

            items(ScheduleEventKind.entries, key = { it.name }) { kind ->
                val rule = state.rule(kind)
                ScheduleKindRuleCard(
                    kind = kind,
                    rule = rule,
                    onToggle = { enabled -> onSetRule(kind, rule.copy(isEnabled = enabled)) },
                    onSelectLeadTime = { leadTime -> onSetRule(kind, rule.copy(leadTime = leadTime)) },
                    onOpenCustomPicker = { customPickerKindName = kind.name },
                )
            }

            item(key = "reset") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                enabled = state.hasCustomRules,
                                role = Role.Button,
                                onClick = { showResetDialog = true },
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.schedule_notification_reset),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (state.hasCustomRules) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleKindRuleCard(
    kind: ScheduleEventKind,
    rule: ScheduleNotificationRule,
    onToggle: (Boolean) -> Unit,
    onSelectLeadTime: (ReminderLeadTime) -> Unit,
    onOpenCustomPicker: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = rule.isEnabled,
                        role = Role.Switch,
                        onValueChange = onToggle,
                    )
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(kind.titleRes),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(checked = rule.isEnabled, onCheckedChange = null)
            }

            AnimatedVisibility(visible = rule.isEnabled) {
                Column {
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { menuExpanded = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.schedule_notification_lead_time),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Box {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = reminderLeadTimeText(rule.leadTime),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Icon(
                                    imageVector = Icons.Outlined.UnfoldMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                            ) {
                                ScheduleNotificationRule.leadTimePresets.forEach { preset ->
                                    val selected = preset == rule.leadTime
                                    DropdownMenuItem(
                                        text = { Text(reminderLeadTimeText(preset)) },
                                        trailingIcon = if (selected) {
                                            { Icon(Icons.Outlined.Check, contentDescription = null) }
                                        } else null,
                                        onClick = {
                                            menuExpanded = false
                                            onSelectLeadTime(preset)
                                        },
                                    )
                                }

                                if (rule.leadTime !in ScheduleNotificationRule.leadTimePresets) {
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(reminderLeadTimeText(rule.leadTime)) },
                                        trailingIcon = { Icon(Icons.Outlined.Check, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onOpenCustomPicker()
                                        },
                                    )
                                }

                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.schedule_notification_custom_menu)) },
                                    leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenCustomPicker()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
