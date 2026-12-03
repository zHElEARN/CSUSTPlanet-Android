package com.zhelearn.csustplanet.ui.features.schedule

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.schedule.CustomCourseSchedule
import com.zhelearn.csustplanet.data.schedule.ScheduleSession
import com.zhelearn.csustplanet.ui.components.CenteredLoadingIndicator
import com.zhelearn.csustplanet.ui.components.EmptyState
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.SnackbarMessage
import com.zhelearn.csustplanet.ui.components.centeredContentWidth

@Composable
internal fun QuickAddCustomCourseScreen(
    schedule: CustomCourseSchedule?,
    initialDay: Int,
    initialStartSection: Int,
    initialEndSection: Int,
    initialWeek: Int,
    weekCount: Int,
    sectionCount: Int,
    state: CustomCourseScheduleState,
    onBack: () -> Unit,
    onSubmit: (name: String, teacher: String, group: String, session: ScheduleSession, onSuccess: () -> Unit) -> Unit,
    onClearMessage: () -> Unit,
    onClearFieldError: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    val safeDay = initialDay.coerceIn(1, 7)
    val safeStart = initialStartSection.coerceIn(1, sectionCount.coerceAtLeast(1))
    val safeEnd = initialEndSection.coerceIn(safeStart, sectionCount.coerceAtLeast(1))
    val safeWeek = initialWeek.coerceIn(1, weekCount.coerceAtLeast(1))

    var name by rememberSaveable { mutableStateOf("") }
    var classroom by rememberSaveable { mutableStateOf("") }
    var teacher by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableIntStateOf(safeDay) }
    var start by rememberSaveable { mutableIntStateOf(safeStart) }
    var end by rememberSaveable { mutableIntStateOf(safeEnd) }
    var weeks by rememberSaveable { mutableStateOf(listOf(safeWeek)) }
    var choosingWeeks by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = state.saving) {}
    SnackbarMessage(snackbar, state.message, onClearMessage)

    Scaffold(
        topBar = {
            PageTopAppBar(
                title = stringResource(R.string.custom_schedule_add_course),
                onBack = { if (!state.saving) onBack() },
                subtitle = schedule?.name,
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .centeredContentWidth()
        when {
            state.settings == null -> CenteredLoadingIndicator(contentModifier)
            schedule == null -> EmptyState(R.string.custom_schedule_missing, contentModifier)
            else -> Column(
                modifier = contentModifier
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionHeading(stringResource(R.string.custom_schedule_course_info))
                CustomFormTextField(
                    label = R.string.custom_schedule_course_name,
                    value = name,
                    onValue = {
                        name = it
                        if (state.fieldError == R.string.custom_schedule_blank_course) onClearFieldError()
                    },
                    error = state.fieldError.takeIf { it == R.string.custom_schedule_blank_course },
                )
                CustomFormTextField(
                    label = R.string.custom_schedule_classroom,
                    value = classroom,
                    onValue = { classroom = it },
                )

                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                SectionHeading(stringResource(R.string.custom_schedule_session_list))

                ScheduleOptionField(
                    label = R.string.schedule_field_weekday,
                    selected = day,
                    choices = listOf(7, 1, 2, 3, 4, 5, 6),
                    optionLabel = { customWeekdayText(it) },
                ) { day = it }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ScheduleOptionField(
                        label = R.string.custom_schedule_start_section,
                        selected = start,
                        choices = (1..sectionCount).toList(),
                        optionLabel = { sectionText(it) },
                        modifier = Modifier.weight(1f),
                    ) {
                        start = it
                        if (state.fieldError == R.string.custom_schedule_section_order) onClearFieldError()
                    }
                    ScheduleOptionField(
                        label = R.string.custom_schedule_end_section,
                        selected = end,
                        choices = (1..sectionCount).toList(),
                        optionLabel = { sectionText(it) },
                        error = state.fieldError.takeIf { it == R.string.custom_schedule_section_order },
                        modifier = Modifier.weight(1f),
                    ) {
                        end = it
                        if (state.fieldError == R.string.custom_schedule_section_order) onClearFieldError()
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = { choosingWeeks = true }) {
                        Text(stringResource(R.string.custom_schedule_pick_weeks))
                        val weeksSummary = when {
                            weeks.isEmpty() -> stringResource(R.string.custom_schedule_unset)
                            weeks.size == 1 -> stringResource(R.string.schedule_course_week, weeks.first())
                            else -> stringResource(R.string.custom_schedule_weeks_selected, weeks.size)
                        }
                        Text(weeksSummary, Modifier.padding(start = 12.dp))
                    }
                    if (weeks.size > 1) {
                        Text(
                            text = stringResource(R.string.custom_schedule_weeks_list, weeks.sorted().joinToString(", ")),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                    if (state.fieldError == R.string.custom_schedule_empty_weeks) {
                        FormHint(R.string.custom_schedule_empty_weeks, isError = true)
                    }
                }

                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                SectionHeading(stringResource(R.string.custom_schedule_more_info))

                CustomFormTextField(
                    label = R.string.custom_schedule_teacher,
                    value = teacher,
                    onValue = { teacher = it },
                )
                CustomFormTextField(
                    label = R.string.custom_schedule_group,
                    value = group,
                    onValue = { group = it },
                )

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TextButton(
                        onClick = onBack,
                        enabled = !state.saving,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.custom_schedule_cancel))
                    }
                    Button(
                        onClick = {
                            onSubmit(
                                name,
                                teacher,
                                group,
                                ScheduleSession(weeks.sorted(), start, end, day, classroom),
                                onBack,
                            )
                        },
                        enabled = !state.saving,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.custom_schedule_submit_add))
                    }
                }
            }
        }
    }

    if (choosingWeeks) {
        ScheduleWeeksDialog(
            initial = weeks,
            weekCount = weekCount,
            onDismiss = { choosingWeeks = false },
            onConfirm = { chosen ->
                weeks = chosen.sorted()
                choosingWeeks = false
                if (state.fieldError == R.string.custom_schedule_empty_weeks && chosen.isNotEmpty()) {
                    onClearFieldError()
                }
            },
        )
    }
}

@Composable
private fun SectionHeading(title: String) {
    Text(
        text = title,
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}
