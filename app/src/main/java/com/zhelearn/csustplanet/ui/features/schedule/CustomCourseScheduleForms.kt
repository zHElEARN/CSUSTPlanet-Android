package com.zhelearn.csustplanet.ui.features.schedule

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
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
import com.zhelearn.csustplanet.data.schedule.ScheduleSession
import com.zhelearn.csustplanet.data.schedule.schoolZone
import com.zhelearn.csustplanet.ui.components.LabelValueRow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
internal fun CustomScheduleInfoSheet(
    schedule: CustomCourseSchedule?,
    defaultName: String,
    schoolStartDate: String?,
    importing: Boolean,
    state: CustomCourseScheduleState,
    snackbar: SnackbarHostState,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (CustomScheduleInfo) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(schedule?.name ?: defaultName) }
    var startDay by rememberSaveable {
        mutableLongStateOf(schedule?.startDate?.let(LocalDate::parse)?.toEpochDay() ?: LocalDate.now(schoolZone).toEpochDay())
    }
    var weekCount by rememberSaveable { mutableIntStateOf(schedule?.weekCount ?: 1) }
    var remarks by rememberSaveable { mutableStateOf(schedule?.remarks.orEmpty()) }
    val date = LocalDate.ofEpochDay(startDay)
    val title = when {
        schedule != null -> R.string.custom_schedule_info
        importing -> R.string.custom_schedule_import
        else -> R.string.custom_schedule_create_empty
    }
    CustomScheduleFormSheet(
        title,
        if (schedule == null) R.string.custom_schedule_create else R.string.custom_schedule_submit_save,
        state.saving,
        snackbar,
        onDismiss,
        onSubmit = { onSubmit(CustomScheduleInfo(name, date, weekCount, remarks)) },
    ) {
        CustomFormTextField(R.string.custom_schedule_name, name, {
            name = it
            if (state.fieldError == R.string.custom_schedule_blank_name) onClearError()
        }, state.fieldError.takeIf { it == R.string.custom_schedule_blank_name })
        if (importing) {
            schoolStartDate?.let {
                LabelValueRow(stringResource(R.string.custom_schedule_start_date), it)
            }
            FormHint(R.string.custom_schedule_import_date_hint)
        } else {
            StartDateField(date, state.fieldError == R.string.custom_schedule_sunday_required) {
                startDay = it.toEpochDay()
                if (state.fieldError == R.string.custom_schedule_sunday_required) onClearError()
            }
            if (schedule == null) FormHint(R.string.custom_schedule_start_date_hint)
        }
        if (schedule != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.custom_schedule_total_weeks), Modifier.weight(1f))
                IconButton(onClick = { weekCount-- }, enabled = weekCount > 1) {
                    Icon(Icons.Outlined.Remove, stringResource(R.string.custom_schedule_decrease_weeks))
                }
                Text(stringResource(R.string.custom_schedule_weeks_value, weekCount))
                IconButton(onClick = { weekCount++ }, enabled = weekCount < 40) {
                    Icon(Icons.Outlined.Add, stringResource(R.string.custom_schedule_increase_weeks))
                }
            }
            CustomFormTextField(R.string.custom_schedule_remarks, remarks, { remarks = it }, singleLine = false)
        }
    }
}

@Composable
internal fun CustomCourseFormSheet(
    course: CustomCourse?,
    state: CustomCourseScheduleState,
    snackbar: SnackbarHostState,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(course?.name.orEmpty()) }
    var teacher by rememberSaveable { mutableStateOf(course?.teacher.orEmpty()) }
    var group by rememberSaveable { mutableStateOf(course?.group.orEmpty()) }
    CustomScheduleFormSheet(
        if (course == null) R.string.custom_schedule_add_course else R.string.custom_schedule_course_info,
        if (course == null) R.string.custom_schedule_submit_add else R.string.custom_schedule_submit_save,
        state.saving,
        snackbar,
        onDismiss,
        onSubmit = { onSave(name, teacher, group) },
    ) {
        CustomFormTextField(R.string.custom_schedule_course_name, name, {
            name = it
            if (state.fieldError != null) onClearError()
        }, state.fieldError)
        CustomFormTextField(R.string.custom_schedule_teacher, teacher, { teacher = it })
        CustomFormTextField(R.string.custom_schedule_group, group, { group = it })
    }
}

@Composable
internal fun CustomSessionFormSheet(
    session: ScheduleSession?,
    weekCount: Int,
    sectionCount: Int,
    state: CustomCourseScheduleState,
    snackbar: SnackbarHostState,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (ScheduleSession) -> Unit,
) {
    var day by rememberSaveable { mutableIntStateOf(session?.day ?: 1) }
    var start by rememberSaveable { mutableIntStateOf(session?.start ?: 1) }
    var end by rememberSaveable { mutableIntStateOf(session?.end ?: 2) }
    var room by rememberSaveable { mutableStateOf(session?.classroom.orEmpty()) }
    var weeks by rememberSaveable { mutableStateOf<List<Int>>(session?.weeks.orEmpty()) }
    var choosingWeeks by rememberSaveable { mutableStateOf(false) }
    CustomScheduleFormSheet(
        if (session == null) R.string.custom_schedule_add_session else R.string.custom_schedule_edit_session,
        if (session == null) R.string.custom_schedule_submit_add else R.string.custom_schedule_submit_save,
        state.saving,
        snackbar,
        onDismiss,
        onSubmit = { onSave(ScheduleSession(weeks.toList(), start, end, day, room)) },
    ) {
        ScheduleOptionField(R.string.schedule_field_weekday, day, listOf(7, 1, 2, 3, 4, 5, 6), { customWeekdayText(it) }) { day = it }
        ScheduleOptionField(R.string.custom_schedule_start_section, start, (1..sectionCount).toList(), { sectionText(it) }) {
            start = it
            if (state.fieldError != null) onClearError()
        }
        ScheduleOptionField(
            R.string.custom_schedule_end_section,
            end,
            (1..sectionCount).toList(),
            { sectionText(it) },
            state.fieldError,
        ) {
            end = it
            if (state.fieldError != null) onClearError()
        }
        CustomFormTextField(R.string.custom_schedule_classroom, room, { room = it })
        TextButton(onClick = { choosingWeeks = true }) {
            Text(stringResource(R.string.custom_schedule_pick_weeks))
            Text(
                if (weeks.isEmpty()) stringResource(R.string.custom_schedule_unset)
                else stringResource(R.string.custom_schedule_weeks_selected, weeks.size),
                Modifier.padding(start = 12.dp),
            )
        }
    }
    if (choosingWeeks) {
        ScheduleWeeksDialog(weeks, weekCount, onDismiss = { choosingWeeks = false }) {
            weeks = it
            choosingWeeks = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomScheduleFormSheet(
    @StringRes title: Int,
    @StringRes submitLabel: Int,
    saving: Boolean,
    snackbar: SnackbarHostState,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
    content: @Composable () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = { if (!saving) onDismiss() },
        sheetGesturesEnabled = !saving,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
    ) {
        Box {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(title),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                content()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.custom_schedule_cancel)) }
                    Button(onClick = onSubmit, enabled = !saving) { Text(stringResource(submitLabel)) }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun CustomFormTextField(
    @StringRes label: Int,
    value: String,
    onValue: (String) -> Unit,
    @StringRes error: Int? = null,
    singleLine: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(label)) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        isError = error != null,
        supportingText = error?.let { { Text(stringResource(it)) } },
    )
}

@Composable
private fun FormHint(@StringRes text: Int, isError: Boolean = false) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.bodySmall,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartDateField(date: LocalDate, invalid: Boolean, onSelect: (LocalDate) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { picking = true }) {
        Text(stringResource(R.string.custom_schedule_start_date))
        Text(date.toString(), Modifier.padding(start = 12.dp))
    }
    FormHint(R.string.custom_schedule_sunday_required, isError = invalid)
    if (picking) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(enabled = dateState.selectedDateMillis != null, onClick = {
                    dateState.selectedDateMillis?.let { onSelect(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    picking = false
                }) { Text(stringResource(R.string.custom_schedule_done)) }
            },
            dismissButton = {
                TextButton(onClick = { picking = false }) { Text(stringResource(R.string.custom_schedule_cancel)) }
            },
        ) {
            DatePicker(dateState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleOptionField(
    @StringRes label: Int,
    selected: Int,
    choices: List<Int>,
    optionLabel: @Composable (Int) -> String,
    @StringRes error: Int? = null,
    onSelect: (Int) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = optionLabel(selected),
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            label = { Text(stringResource(label)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            isError = error != null,
            supportingText = error?.let { { Text(stringResource(it)) } },
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 300.dp),
        ) {
            choices.forEach { choice ->
                DropdownMenuItem(text = { Text(optionLabel(choice)) }, onClick = {
                    onSelect(choice)
                    expanded = false
                })
            }
        }
    }
}

@Composable
private fun ScheduleWeeksDialog(
    initial: List<Int>,
    weekCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (List<Int>) -> Unit,
) {
    var weeks by rememberSaveable { mutableStateOf(initial) }
    val available = 1..weekCount
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.custom_schedule_pick_weeks)) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                FlowRow {
                    TextButton(onClick = { weeks = available.toList() }) {
                        Text(stringResource(R.string.custom_schedule_all_weeks))
                    }
                    TextButton(onClick = { weeks = (1..weekCount step 2).toList() }) {
                        Text(stringResource(R.string.custom_schedule_odd_weeks))
                    }
                    TextButton(onClick = { weeks = (2..weekCount step 2).toList() }) {
                        Text(stringResource(R.string.custom_schedule_even_weeks))
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    maxItemsInEachRow = 5,
                ) {
                    available.forEach { week ->
                        val selected = week in weeks
                        FilterChip(
                            selected = selected,
                            onClick = { weeks = if (selected) weeks - week else weeks + week },
                            label = { Text(week.toString()) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(weeks.toList()) }) { Text(stringResource(R.string.custom_schedule_done)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.custom_schedule_cancel)) }
        },
    )
}

@Composable
private fun sectionText(section: Int): String = stringResource(R.string.custom_schedule_single_section, section)

@Composable
internal fun customWeekdayText(day: Int): String = stringResource(
    when (day) {
        1 -> R.string.schedule_weekday_monday
        2 -> R.string.schedule_weekday_tuesday
        3 -> R.string.schedule_weekday_wednesday
        4 -> R.string.schedule_weekday_thursday
        5 -> R.string.schedule_weekday_friday
        6 -> R.string.schedule_weekday_saturday
        else -> R.string.schedule_weekday_sunday
    },
)
