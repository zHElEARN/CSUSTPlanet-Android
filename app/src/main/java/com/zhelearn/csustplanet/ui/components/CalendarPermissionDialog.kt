package com.zhelearn.csustplanet.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.notification.NotificationPermissionHelper
import kotlinx.coroutines.launch

@Composable
internal fun CalendarPermissionDeniedDialog(
    snackbarHost: SnackbarHostState,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val openSettingsError = stringResource(R.string.notification_open_settings_error)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.course_schedule_calendar_permission_denied_title)) },
        text = { Text(stringResource(R.string.course_schedule_calendar_permission_denied_message)) },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    if (!NotificationPermissionHelper.openAppDetailsSettings(context)) {
                        scope.launch { snackbarHost.showSnackbar(openSettingsError) }
                    }
                },
            ) {
                Text(stringResource(R.string.schedule_notification_go_settings))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.custom_schedule_cancel))
            }
        },
    )
}
