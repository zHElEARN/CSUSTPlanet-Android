package com.zhelearn.csustplanet.ui.profile.notification

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.notification.ReminderLeadTime

@Composable
internal fun reminderLeadTimeText(
    leadTime: ReminderLeadTime,
    @StringRes zeroLabelRes: Int = R.string.schedule_notification_at_time,
): String {
    if (leadTime.totalMinutes <= 0) {
        return stringResource(zeroLabelRes)
    }
    return stringResource(R.string.schedule_notification_lead_before, reminderDurationText(leadTime))
}

@Composable
internal fun reminderDurationText(leadTime: ReminderLeadTime): String {
    if (leadTime.totalMinutes <= 0) {
        return stringResource(R.string.schedule_notification_duration_zero)
    }
    val parts = buildList {
        if (leadTime.days > 0) add(stringResource(R.string.schedule_notification_unit_day, leadTime.days))
        if (leadTime.hours > 0) add(stringResource(R.string.schedule_notification_unit_hour, leadTime.hours))
        if (leadTime.minutes > 0) add(stringResource(R.string.schedule_notification_unit_minute, leadTime.minutes))
    }
    return parts.joinToString(" ")
}

@Composable
internal fun ReminderLeadTimeSelectorRow(
    label: String,
    leadTime: ReminderLeadTime,
    presets: List<ReminderLeadTime>,
    onSelectLeadTime: (ReminderLeadTime) -> Unit,
    onOpenCustomPicker: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @StringRes zeroLabelRes: Int = R.string.schedule_notification_at_time,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button) { menuExpanded = true }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        Box {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = reminderLeadTimeText(leadTime, zeroLabelRes),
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
                presets.forEach { preset ->
                    val selected = preset == leadTime
                    DropdownMenuItem(
                        text = { Text(reminderLeadTimeText(preset, zeroLabelRes)) },
                        trailingIcon = if (selected) {
                            { Icon(Icons.Outlined.Check, contentDescription = null) }
                        } else null,
                        onClick = {
                            menuExpanded = false
                            onSelectLeadTime(preset)
                        },
                    )
                }

                if (leadTime !in presets) {
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(reminderLeadTimeText(leadTime, zeroLabelRes)) },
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

@Composable
internal fun ReminderLeadTimeCustomDialog(
    initialValue: ReminderLeadTime,
    maxLeadTime: ReminderLeadTime,
    onConfirm: (ReminderLeadTime) -> Unit,
    onDismiss: () -> Unit,
    @StringRes zeroLabelRes: Int = R.string.schedule_notification_at_time,
) {
    val clampedInitial = initialValue.clamped(maxLeadTime)
    val showsDays = maxLeadTime.totalMinutes >= ReminderLeadTime.MINUTES_PER_DAY
    val showsHours = maxLeadTime.totalMinutes >= ReminderLeadTime.MINUTES_PER_HOUR

    val initialDays = if (showsDays) clampedInitial.days else 0
    val initialHours = when {
        showsDays -> clampedInitial.hours
        showsHours -> clampedInitial.totalMinutes / ReminderLeadTime.MINUTES_PER_HOUR
        else -> 0
    }
    val initialMinutes = if (showsHours) {
        clampedInitial.totalMinutes % ReminderLeadTime.MINUTES_PER_HOUR
    } else {
        clampedInitial.totalMinutes
    }

    var daysText by rememberSaveable(initialValue.totalMinutes) {
        mutableStateOf(if (initialDays > 0) initialDays.toString() else "")
    }
    var hoursText by rememberSaveable(initialValue.totalMinutes) {
        mutableStateOf(if (initialHours > 0) initialHours.toString() else "")
    }
    var minutesText by rememberSaveable(initialValue.totalMinutes) {
        mutableStateOf(if (initialMinutes > 0) initialMinutes.toString() else "")
    }

    val days = if (showsDays) daysText.toIntOrNull() ?: 0 else 0
    val hours = if (showsHours) hoursText.toIntOrNull() ?: 0 else 0
    val minutes = minutesText.toIntOrNull() ?: 0
    val totalMinutesLong = days.toLong() * ReminderLeadTime.MINUTES_PER_DAY +
        hours.toLong() * ReminderLeadTime.MINUTES_PER_HOUR +
        minutes.toLong()
    val isExceedingMax = totalMinutesLong > maxLeadTime.totalMinutes.toLong()
    val draftLeadTime = ReminderLeadTime(totalMinutesLong.coerceIn(0L, maxLeadTime.totalMinutes.toLong()).toInt())

    fun confirmIfValid() {
        if (!isExceedingMax) {
            onConfirm(draftLeadTime)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.schedule_notification_custom_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (showsDays) {
                        DurationInputField(
                            value = daysText,
                            onValueChange = { daysText = it.filter(Char::isDigit).take(2) },
                            label = stringResource(R.string.schedule_notification_custom_days),
                            isError = isExceedingMax,
                            imeAction = ImeAction.Next,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (showsHours) {
                        DurationInputField(
                            value = hoursText,
                            onValueChange = { hoursText = it.filter(Char::isDigit).take(3) },
                            label = stringResource(R.string.schedule_notification_custom_hours),
                            isError = isExceedingMax,
                            imeAction = ImeAction.Next,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    DurationInputField(
                        value = minutesText,
                        onValueChange = { minutesText = it.filter(Char::isDigit).take(4) },
                        label = stringResource(R.string.schedule_notification_custom_minutes),
                        isError = isExceedingMax,
                        imeAction = ImeAction.Done,
                        onDone = ::confirmIfValid,
                        modifier = Modifier.weight(1f),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!isExceedingMax) {
                        Text(
                            text = stringResource(
                                R.string.schedule_notification_custom_current,
                                reminderLeadTimeText(draftLeadTime, zeroLabelRes),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = stringResource(
                            R.string.schedule_notification_custom_max,
                            reminderDurationText(maxLeadTime),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isExceedingMax) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = ::confirmIfValid,
                enabled = !isExceedingMax,
            ) {
                Text(stringResource(R.string.schedule_notification_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.schedule_notification_cancel))
            }
        },
    )
}

@Composable
private fun DurationInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isError: Boolean,
    imeAction: ImeAction,
    modifier: Modifier = Modifier,
    onDone: (() -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = { Text(label) },
        placeholder = { Text("0") },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(
            onDone = { onDone?.invoke() },
        ),
    )
}
