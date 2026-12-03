package com.zhelearn.csustplanet.ui.features.schedule

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.isInputValid
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.schedule.CustomScheduleEvent
import com.zhelearn.csustplanet.data.schedule.schoolZone
import com.zhelearn.csustplanet.ui.components.LabelValueRow
import com.zhelearn.csustplanet.ui.components.SnackbarMessage
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.Locale

private enum class TimeTarget { Start, End }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CustomScheduleEventFormSheet(
    event: CustomScheduleEvent?,
    state: CustomEventEditorState,
    onClearMessage: () -> Unit,
    onClearTitleError: () -> Unit,
    onClearTimeError: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (title: String, day: LocalDate, start: LocalTime, end: LocalTime, location: String, notes: String) -> Unit,
) {
    val isNew = event == null
    val initialDay = remember(event?.id) {
        event?.start?.atZone(schoolZone)?.toLocalDate() ?: LocalDate.now(schoolZone)
    }
    val initialStart = remember(event?.id) {
        event?.start?.atZone(schoolZone)?.toLocalTime() ?: LocalTime.of(9, 0)
    }
    val initialEnd = remember(event?.id) {
        event?.end?.atZone(schoolZone)?.toLocalTime() ?: LocalTime.of(10, 0)
    }

    var title by rememberSaveable(event?.id) { mutableStateOf(event?.title.orEmpty()) }
    var location by rememberSaveable(event?.id) { mutableStateOf(event?.location.orEmpty()) }
    var notes by rememberSaveable(event?.id) { mutableStateOf(event?.notes.orEmpty()) }
    var dayEpoch by rememberSaveable(event?.id) { mutableLongStateOf(initialDay.toEpochDay()) }
    var startMinutes by rememberSaveable(event?.id) { mutableIntStateOf(initialStart.hour * 60 + initialStart.minute) }
    var endMinutes by rememberSaveable(event?.id) { mutableIntStateOf(initialEnd.hour * 60 + initialEnd.minute) }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var pickingTime by rememberSaveable { mutableStateOf<TimeTarget?>(null) }

    val day = LocalDate.ofEpochDay(dayEpoch)
    val startTime = LocalTime.of(startMinutes / 60, startMinutes % 60)
    val endTime = LocalTime.of(endMinutes / 60, endMinutes % 60)
    val snackbar = remember { SnackbarHostState() }
    SnackbarMessage(snackbar, state.message, onClearMessage)
    val isBusy by rememberUpdatedState(state.busy)

    ModalBottomSheet(
        onDismissRequest = { if (!state.busy) onDismiss() },
        sheetGesturesEnabled = !state.busy,
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = !state.busy,
            shouldDismissOnClickOutside = !state.busy,
        ),
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            confirmValueChange = { !isBusy || it != SheetValue.Hidden },
        ),
    ) {
        Box {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(if (isNew) R.string.schedule_custom_new else R.string.schedule_custom_edit),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                SectionLabel(R.string.schedule_custom_info)
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (state.titleError != null) onClearTitleError()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.schedule_custom_title)) },
                    singleLine = true,
                    enabled = !state.busy,
                    isError = state.titleError != null,
                    supportingText = state.titleError?.let { { Text(stringResource(it)) } },
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.schedule_custom_location)) },
                    singleLine = true,
                    enabled = !state.busy,
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.schedule_custom_notes)) },
                    minLines = 2,
                    maxLines = 5,
                    enabled = !state.busy,
                )
                SectionLabel(R.string.schedule_custom_time)
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    SchedulePickerRow(
                        label = stringResource(R.string.schedule_custom_date),
                        value = scheduleDetailDayText(day),
                        enabled = !state.busy,
                        onClick = { pickingDate = true },
                    )
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    SchedulePickerRow(
                        label = stringResource(R.string.schedule_custom_start),
                        value = formatTime(startTime),
                        enabled = !state.busy,
                        onClick = { pickingTime = TimeTarget.Start },
                    )
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    SchedulePickerRow(
                        label = stringResource(R.string.schedule_custom_end),
                        value = formatTime(endTime),
                        enabled = !state.busy,
                        onClick = { pickingTime = TimeTarget.End },
                    )
                }
                state.timeError?.let { error ->
                    Text(
                        stringResource(error),
                        Modifier.padding(horizontal = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, enabled = !state.busy) {
                        Text(stringResource(R.string.schedule_custom_cancel))
                    }
                    Button(
                        onClick = { onSave(title, day, startTime, endTime, location, notes) },
                        enabled = !state.busy,
                    ) {
                        Text(stringResource(R.string.schedule_custom_save))
                    }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }

    if (pickingDate) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(enabled = dateState.selectedDateMillis != null, onClick = {
                    dateState.selectedDateMillis?.let {
                        dayEpoch = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        if (state.timeError != null) onClearTimeError()
                    }
                    pickingDate = false
                }) { Text(stringResource(R.string.schedule_custom_done)) }
            },
            dismissButton = {
                TextButton(onClick = { pickingDate = false }) { Text(stringResource(R.string.schedule_custom_cancel)) }
            },
        ) {
            DatePicker(dateState)
        }
    }

    pickingTime?.let { target ->
        val initial = if (target == TimeTarget.Start) startTime else endTime
        ScheduleTimePickerDialog(
            titleRes = if (target == TimeTarget.Start) R.string.schedule_custom_pick_start else R.string.schedule_custom_pick_end,
            initial = initial,
            onDismiss = { pickingTime = null },
            onConfirm = { picked ->
                val minutes = picked.hour * 60 + picked.minute
                if (target == TimeTarget.Start) startMinutes = minutes else endMinutes = minutes
                if (state.timeError != null) onClearTimeError()
                pickingTime = null
            },
        )
    }
}

@Composable
private fun SectionLabel(@StringRes label: Int) {
    Text(
        stringResource(label),
        Modifier.padding(start = 4.dp, top = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun SchedulePickerRow(label: String, value: String, enabled: Boolean, onClick: () -> Unit) {
    LabelValueRow(
        label = label,
        value = value,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    )
}

@Composable
private fun ScheduleTimePickerDialog(
    @StringRes titleRes: Int,
    initial: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    var useKeyboardInput by rememberSaveable { mutableStateOf(false) }
    val timeState = rememberTimePickerState(
        initialHour = initial.hour,
        initialMinute = initial.minute,
        is24Hour = true,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(titleRes), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = { useKeyboardInput = !useKeyboardInput }) {
                    Icon(
                        if (useKeyboardInput) Icons.Outlined.AccessTime else Icons.Outlined.Keyboard,
                        contentDescription = stringResource(R.string.schedule_custom_toggle_input),
                    )
                }
            }
        },
        text = {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (useKeyboardInput) TimeInput(timeState) else TimePicker(timeState)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !useKeyboardInput || timeState.isInputValid,
                onClick = { onConfirm(LocalTime.of(timeState.hour, timeState.minute)) },
            ) {
                Text(stringResource(R.string.schedule_custom_done))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.schedule_custom_cancel)) }
        },
    )
}

private fun formatTime(time: LocalTime): String =
    String.format(Locale.SIMPLIFIED_CHINESE, "%02d:%02d", time.hour, time.minute)
