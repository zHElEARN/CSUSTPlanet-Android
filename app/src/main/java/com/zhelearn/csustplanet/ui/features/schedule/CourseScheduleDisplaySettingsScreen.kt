package com.zhelearn.csustplanet.ui.features.schedule

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.schedule.CourseScheduleDisplaySettings
import com.zhelearn.csustplanet.data.schedule.CourseScheduleFontWeight
import com.zhelearn.csustplanet.data.schedule.CourseScheduleTextStyle
import com.zhelearn.csustplanet.data.schedule.schoolSectionTimes
import com.zhelearn.csustplanet.ui.components.CenteredLoadingIndicator
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.SnackbarMessage
import com.zhelearn.csustplanet.ui.components.centeredContentWidth
import kotlin.math.roundToInt

@Composable
internal fun CourseScheduleDisplaySettingsScreen(
    state: CourseScheduleDisplaySettingsUiState,
    onBack: () -> Unit,
    onUpdate: ((CourseScheduleDisplaySettings) -> CourseScheduleDisplaySettings) -> Unit,
    onReset: () -> Unit,
    onClearError: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }

    SnackbarMessage(
        hostState = snackbar,
        messageRes = R.string.course_schedule_display_save_failed.takeIf { state.saveFailed },
        onMessageShown = onClearError,
    )

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.course_schedule_display_reset)) },
            text = { Text(stringResource(R.string.course_schedule_display_reset_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onReset()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.course_schedule_display_reset_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.custom_schedule_cancel))
                }
            },
        )
    }

    Scaffold(
        topBar = { PageTopAppBar(stringResource(R.string.course_schedule_display_settings), onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val bodyModifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .consumeWindowInsets(padding)

        if (!state.ready) {
            CenteredLoadingIndicator(bodyModifier)
            return@Scaffold
        }

        val config = state.settings
        BoxWithConstraints(bodyModifier) {
            val previewScrollHeight = (maxHeight * 0.32f).coerceIn(112.dp, 185.dp)

            Column(Modifier.fillMaxSize()) {
                CourseScheduleDisplayPreview(
                    displaySettings = config,
                    preview = state.preview,
                    scrollAreaHeight = previewScrollHeight,
                )
                HorizontalDivider()

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .centeredContentWidth(),
                    contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    item(key = "grid") {
                        DisplaySettingsSection(
                            title = stringResource(R.string.course_schedule_display_grid_section),
                            footer = stringResource(R.string.course_schedule_display_grid_footer),
                        ) {
                            IntSliderRow(
                                title = stringResource(R.string.course_schedule_display_section_height),
                                valueText = stringResource(R.string.course_schedule_display_unit_dp, config.sectionHeightDp),
                                value = config.sectionHeightDp,
                                valueRange = CourseScheduleDisplaySettings.SECTION_HEIGHT_RANGE,
                                step = CourseScheduleDisplaySettings.SECTION_HEIGHT_STEP,
                                onValueChange = { height -> onUpdate { it.copy(sectionHeightDp = height) } },
                            )
                        }
                    }

                    item(key = "course_name") {
                        DisplaySettingsSection(title = stringResource(R.string.custom_schedule_course_name)) {
                            TextStyleControls(
                                style = config.courseName,
                                fontSizeRange = CourseScheduleDisplaySettings.COURSE_NAME_FONT_SIZE_RANGE,
                                onChange = { style -> onUpdate { it.copy(courseName = style) } },
                            )
                        }
                    }

                    item(key = "classroom") {
                        OptionalTextStyleSection(
                            title = stringResource(R.string.custom_schedule_classroom),
                            toggleLabel = stringResource(R.string.course_schedule_display_show_classroom),
                            visible = config.isClassroomVisible,
                            style = config.classroom,
                            onVisibleChange = { visible -> onUpdate { it.copy(isClassroomVisible = visible) } },
                            onStyleChange = { style -> onUpdate { it.copy(classroom = style) } },
                        )
                    }

                    item(key = "teacher") {
                        OptionalTextStyleSection(
                            title = stringResource(R.string.custom_schedule_teacher),
                            toggleLabel = stringResource(R.string.course_schedule_display_show_teacher),
                            visible = config.isTeacherVisible,
                            style = config.teacher,
                            onVisibleChange = { visible -> onUpdate { it.copy(isTeacherVisible = visible) } },
                            onStyleChange = { style -> onUpdate { it.copy(teacher = style) } },
                        )
                    }

                    item(key = "reset") {
                        TextButton(
                            onClick = { showResetDialog = true },
                            enabled = config != CourseScheduleDisplaySettings.Default,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.course_schedule_display_reset))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DisplaySettingsSection(
    title: String,
    footer: String? = null,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .semantics { heading() },
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleMedium,
        )
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            content = content,
        )
        if (footer != null) {
            Text(
                text = footer,
                modifier = Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OptionalTextStyleSection(
    title: String,
    toggleLabel: String,
    visible: Boolean,
    style: CourseScheduleTextStyle,
    onVisibleChange: (Boolean) -> Unit,
    onStyleChange: (CourseScheduleTextStyle) -> Unit,
) {
    DisplaySettingsSection(title = title) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(value = visible, role = Role.Switch, onValueChange = onVisibleChange)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(toggleLabel, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = visible, onCheckedChange = null)
            }
            AnimatedVisibility(visible = visible) {
                Column {
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    TextStyleControls(
                        style = style,
                        fontSizeRange = CourseScheduleDisplaySettings.DETAIL_FONT_SIZE_RANGE,
                        onChange = onStyleChange,
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseScheduleDisplayPreview(
    displaySettings: CourseScheduleDisplaySettings,
    preview: CourseSchedulePreviewData,
    scrollAreaHeight: Dp,
) {
    val sectionTimes = remember { schoolSectionTimes() }
    val rowHeight = displaySettings.sectionHeightDp.dp
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.centeredContentWidth().padding(horizontal = 5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.width(34.dp))
                scheduleWeekdays.forEach { day ->
                    Text(
                        text = day,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(scrollAreaHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 4.dp, bottom = 12.dp),
            ) {
                Column(Modifier.width(34.dp)) {
                    preview.sections.forEach { section ->
                        val times = sectionTimes.getOrNull(section - 1)
                        Column(
                            modifier = Modifier.height(rowHeight).fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text("$section", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                            if (times != null) {
                                Text(times.start, fontSize = 8.sp, lineHeight = 10.sp, maxLines = 1, softWrap = false, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(times.end, fontSize = 8.sp, lineHeight = 10.sp, maxLines = 1, softWrap = false, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                (0..6).forEach { dayColumn ->
                    val column = preview.columns[dayColumn] ?: PreviewDayColumn.Split(null, null)
                    Column(Modifier.weight(1f)) {
                        when (column) {
                            is PreviewDayColumn.Double -> PreviewCardSlot(column.card, displaySettings, rowHeight * 2)
                            is PreviewDayColumn.Split -> {
                                PreviewCardSlot(column.first, displaySettings, rowHeight)
                                PreviewCardSlot(column.second, displaySettings, rowHeight)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewCardSlot(
    card: PreviewCourseCard?,
    displaySettings: CourseScheduleDisplaySettings,
    height: Dp,
) {
    val slotModifier = Modifier.fillMaxWidth().height(height).padding(1.dp)
    if (card != null) {
        CourseScheduleCard(
            courseName = card.courseName,
            classroom = card.classroom,
            teacher = card.teacher,
            color = card.color,
            displaySettings = displaySettings,
            modifier = slotModifier,
        )
    } else {
        Box(
            modifier = slotModifier
                .clip(MaterialTheme.shapes.extraSmall)
                .background(MaterialTheme.colorScheme.surfaceContainerLow),
        )
    }
}

@Composable
private fun TextStyleControls(
    style: CourseScheduleTextStyle,
    fontSizeRange: IntRange,
    onChange: (CourseScheduleTextStyle) -> Unit,
) {
    Column {
        IntSliderRow(
            title = stringResource(R.string.course_schedule_display_font_size),
            valueText = stringResource(R.string.course_schedule_display_unit_sp, style.fontSizeSp),
            value = style.fontSizeSp,
            valueRange = fontSizeRange,
            step = 1,
            onValueChange = { fontSizeSp -> onChange(style.copy(fontSizeSp = fontSizeSp)) },
        )
        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
        OptionPickerRow(
            title = stringResource(R.string.course_schedule_display_font_weight),
            selected = style.weight,
            options = CourseScheduleFontWeight.entries,
            optionLabel = { stringResource(it.labelRes()) },
            onSelect = { weight -> onChange(style.copy(weight = weight)) },
        )
        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
        OptionPickerRow(
            title = stringResource(R.string.course_schedule_display_max_lines),
            selected = style.maxLines,
            options = CourseScheduleDisplaySettings.LINE_LIMIT_OPTIONS,
            optionLabel = { count ->
                if (count > 0) stringResource(R.string.course_schedule_display_lines_count, count)
                else stringResource(R.string.course_schedule_display_lines_unlimited)
            },
            onSelect = { maxLines -> onChange(style.copy(maxLines = maxLines)) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IntSliderRow(
    title: String,
    valueText: String,
    value: Int,
    valueRange: IntRange,
    step: Int,
    onValueChange: (Int) -> Unit,
) {
    val totalSteps = (valueRange.last - valueRange.first) / step - 1
    val sliderState = rememberSliderState(
        value = value.toFloat(),
        steps = totalSteps,
        trackRange = valueRange.first.toFloat()..valueRange.last.toFloat(),
    )
    LaunchedEffect(value) {
        val target = value.toFloat()
        if (sliderState.value != target) sliderState.value = target
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            state = sliderState,
            onValueChange = { raw ->
                val snapped = raw.roundToInt()
                sliderState.value = snapped.toFloat()
                if (snapped != value) onValueChange(snapped)
            },
        )
    }
}

@Composable
private fun <T> OptionPickerRow(
    title: String,
    selected: T,
    options: List<T>,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { expanded = true }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Box {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = optionLabel(selected),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    imageVector = Icons.Outlined.UnfoldMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(optionLabel(option)) },
                        trailingIcon = if (option == selected) {
                            { Icon(Icons.Outlined.Check, contentDescription = null) }
                        } else {
                            null
                        },
                        onClick = {
                            expanded = false
                            onSelect(option)
                        },
                    )
                }
            }
        }
    }
}

private fun CourseScheduleFontWeight.labelRes(): Int = when (this) {
    CourseScheduleFontWeight.Regular -> R.string.course_schedule_display_weight_regular
    CourseScheduleFontWeight.Medium -> R.string.course_schedule_display_weight_medium
    CourseScheduleFontWeight.SemiBold -> R.string.course_schedule_display_weight_semibold
    CourseScheduleFontWeight.Bold -> R.string.course_schedule_display_weight_bold
}
