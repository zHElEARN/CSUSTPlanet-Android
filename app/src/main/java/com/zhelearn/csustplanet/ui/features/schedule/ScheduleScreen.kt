package com.zhelearn.csustplanet.ui.features.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.schedule.CustomScheduleEvent
import com.zhelearn.csustplanet.data.schedule.ScheduleEvent
import com.zhelearn.csustplanet.data.schedule.ScheduleEventKind
import com.zhelearn.csustplanet.data.schedule.schoolZone
import com.zhelearn.csustplanet.ui.components.CenteredLoadingIndicator
import com.zhelearn.csustplanet.ui.components.centeredContentWidth
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

@Composable
internal fun ScheduleScreen(
    state: ScheduleUiState,
    onToggleKind: (ScheduleEventKind) -> Unit,
    onShowEnded: (Boolean) -> Unit,
    onRestoreFilter: () -> Unit,
    onLoadCustomEvent: (String, (CustomScheduleEvent) -> Unit) -> Unit,
    onSaveCustomEvent: (String?, String, LocalDate, LocalTime, LocalTime, String?, String?, () -> Unit) -> Unit,
    onDeleteCustomEvent: (String, () -> Unit) -> Unit,
    onClearEditorMessage: () -> Unit,
    onClearTitleError: () -> Unit,
    onClearTimeError: () -> Unit,
    onResetEditorErrors: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val allKindsMask = (1 shl ScheduleEventKind.entries.size) - 1
    val kindsMask = state.selectedKinds.fold(0) { mask, kind -> mask or (1 shl kind.ordinal) }
    val filterKey = kindsMask or (if (state.showsEnded) 0 else 1 shl ScheduleEventKind.entries.size)
    var appliedFilterKey by rememberSaveable { mutableIntStateOf(filterKey) }
    var filterOpen by rememberSaveable { mutableStateOf(false) }
    var createFormOpen by rememberSaveable { mutableStateOf(false) }
    var shouldScrollToday by rememberSaveable { mutableStateOf(true) }
    var selectedDayEpoch by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedEventId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingCustomEvent by rememberSaveable(stateSaver = customScheduleEventSaver) { mutableStateOf(null) }
    val timeline = state.timeline
    val selectedEvent = remember(state.events, selectedEventId) {
        selectedEventId?.let { id -> state.events.firstOrNull { it.id == id } }
    }
    val today = state.now.atZone(schoolZone).toLocalDate()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val activeDay = selectedDayEpoch?.let(LocalDate::ofEpochDay)
        ?: timeline?.sections?.getOrNull(listState.firstVisibleItemIndex)?.activeDate(today) ?: today

    LaunchedEffect(filterKey) {
        if (appliedFilterKey != filterKey) {
            appliedFilterKey = filterKey
            shouldScrollToday = true
        }
    }
    LaunchedEffect(timeline, shouldScrollToday) {
        if (timeline != null && shouldScrollToday) {
            timeline.targetIndex(today)?.let { index ->
                listState.scrollToItem(index)
                selectedDayEpoch = timeline.sections[index].activeDate(today).toEpochDay()
            }
            shouldScrollToday = false
        }
    }
    LaunchedEffect(listState, timeline, today) {
        if (timeline != null) {
            snapshotFlow { listState.firstVisibleItemIndex }.distinctUntilChanged().drop(1).collect { index ->
                selectedDayEpoch = timeline.sections.getOrNull(index)?.activeDate(today)?.toEpochDay()
            }
        }
    }

    fun scrollToDate(date: LocalDate) {
        timeline?.targetIndex(date)?.let { index ->
            val selected = timeline.sections[index].activeDate(today).toEpochDay()
            selectedDayEpoch = selected
            scope.launch {
                listState.animateScrollToItem(index)
                selectedDayEpoch = selected
            }
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tab_schedule)) },
                actions = {
                    TextButton(onClick = { scrollToDate(today) }, enabled = activeDay != today) {
                        Text(stringResource(R.string.schedule_today))
                    }
                    IconButton(onClick = { filterOpen = true }) {
                        BadgedBox(badge = { if (kindsMask != allKindsMask || !state.showsEnded) Badge() }) {
                            Icon(Icons.Outlined.FilterList, contentDescription = stringResource(R.string.schedule_filter))
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    onResetEditorErrors()
                    createFormOpen = true
                },
            ) {
                Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.schedule_custom_new))
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).centeredContentWidth()) {
            ScheduleDateHeader(activeDay, today, timeline?.eventDates.orEmpty(), onSelect = ::scrollToDate)
            if (timeline == null) {
                CenteredLoadingIndicator(Modifier.fillMaxWidth().weight(1f))
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(bottom = 88.dp),
                ) {
                    items(timeline.sections, key = { it.key }, contentType = { if (it is ScheduleSection.Day) "day" else "empty" }) { section ->
                        when (section) {
                            is ScheduleSection.Day -> ScheduleDaySection(section, timeline.indicator, state.now) {
                                onResetEditorErrors()
                                selectedEventId = it.id
                            }
                            is ScheduleSection.Empty -> ScheduleEmptySection(section, timeline.indicator, today)
                        }
                    }
                }
            }
        }
    }
    if (filterOpen) {
        ScheduleFilterSheet(
            kinds = state.selectedKinds,
            showsEnded = state.showsEnded,
            onToggleKind = onToggleKind,
            onShowEnded = onShowEnded,
            onRestore = onRestoreFilter,
            onDismiss = { filterOpen = false },
        )
    }
    if (editingCustomEvent == null) {
        selectedEvent?.let { event ->
            ScheduleEventDetailSheet(
                event = event,
                editorState = state.editor,
                onClearMessage = onClearEditorMessage,
                onEditCustom = {
                    onLoadCustomEvent(event.id) { loaded ->
                        onResetEditorErrors()
                        editingCustomEvent = loaded
                    }
                },
                onDeleteCustom = {
                    onDeleteCustomEvent(event.id) { selectedEventId = null }
                },
                onDismiss = {
                    onResetEditorErrors()
                    selectedEventId = null
                },
            )
        }
    }
    if (createFormOpen) {
        CustomScheduleEventFormSheet(
            event = null,
            state = state.editor,
            onClearMessage = onClearEditorMessage,
            onClearTitleError = onClearTitleError,
            onClearTimeError = onClearTimeError,
            onDismiss = {
                onResetEditorErrors()
                createFormOpen = false
            },
            onSave = { title, day, start, end, location, notes ->
                onSaveCustomEvent(null, title, day, start, end, location, notes) {
                    createFormOpen = false
                }
            },
        )
    }
    editingCustomEvent?.let { record ->
        CustomScheduleEventFormSheet(
            event = record,
            state = state.editor,
            onClearMessage = onClearEditorMessage,
            onClearTitleError = onClearTitleError,
            onClearTimeError = onClearTimeError,
            onDismiss = {
                onResetEditorErrors()
                editingCustomEvent = null
            },
            onSave = { title, day, start, end, location, notes ->
                onSaveCustomEvent(record.id, title, day, start, end, location, notes) {
                    editingCustomEvent = null
                    selectedEventId = null
                }
            },
        )
    }
}

@Composable
private fun ScheduleDateHeader(active: LocalDate, today: LocalDate, eventDates: Set<LocalDate>, onSelect: (LocalDate) -> Unit) {
    val start = active.minusDays((active.dayOfWeek.value % 7).toLong())
    val primary = MaterialTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(7) { index ->
            val date = start.plusDays(index.toLong())
            val selected = date == active
            val isToday = date == today
            val description = scheduleDayText(date)
            Column(
                modifier = Modifier.weight(1f).selectable(selected = selected, onClick = { onSelect(date) }, role = Role.Tab)
                    .semantics { contentDescription = description }.padding(vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(scheduleWeekdayText(date), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(
                    Modifier.size(32.dp)
                        .then(if (selected) Modifier.background(primary, CircleShape)
                            else if (isToday) Modifier.border(1.dp, primary.copy(alpha = 0.45f), CircleShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(date.dayOfMonth.toString(), fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                }
                Box(Modifier.size(5.dp), contentAlignment = Alignment.Center) {
                    if (date in eventDates) Box(Modifier.size(4.dp).background(primary, CircleShape))
                    else if (isToday) Box(Modifier.size(5.dp).border(1.dp, primary.copy(alpha = 0.5f), CircleShape))
                }
            }
        }
    }
}

@Composable
private fun ScheduleDaySection(section: ScheduleSection.Day, indicator: ScheduleIndicator?, now: Instant, onSelect: (ScheduleEvent) -> Unit) {
    val today = now.atZone(schoolZone).toLocalDate()
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(dayTitle(section.date, today), Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                color = if (section.date == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            Text(stringResource(R.string.schedule_event_count, section.events.size), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        section.events.forEachIndexed { index, event ->
            if (indicator == ScheduleIndicator.BeforeEvent(event.id)) ScheduleCurrentTimeIndicator()
            else if (index > 0) Spacer(Modifier.height(8.dp))
            ScheduleEventRow(event, event.isEnded(now)) { onSelect(event) }
        }
        if (indicator == ScheduleIndicator.AfterDay(section.date)) ScheduleCurrentTimeIndicator()
    }
}

@Composable
private fun ScheduleEmptySection(section: ScheduleSection.Empty, indicator: ScheduleIndicator?, today: LocalDate) {
    val count = ChronoUnit.DAYS.between(section.start, section.end) + 1
    val title = if (count == 1L) dayTitle(section.start, today)
        else stringResource(R.string.schedule_date_range, scheduleDayText(section.start), scheduleDayText(section.end))
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold)
            if (count > 1) Text(stringResource(R.string.schedule_continuous_days, count),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (indicator == ScheduleIndicator.InEmptySection(section.key)) ScheduleCurrentTimeIndicator()
        Text(stringResource(R.string.schedule_no_events), Modifier.fillMaxWidth().padding(vertical = 12.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun dayTitle(date: LocalDate, today: LocalDate): String {
    val relative = when (date) {
        today -> stringResource(R.string.schedule_today)
        today.minusDays(1) -> stringResource(R.string.schedule_yesterday)
        today.plusDays(1) -> stringResource(R.string.schedule_tomorrow)
        else -> null
    }
    val day = scheduleDayText(date)
    return if (relative == null) day else stringResource(R.string.schedule_relative_day, relative, day)
}

@Composable
private fun ScheduleEventRow(event: ScheduleEvent, ended: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val tint = if (ended) scheme.onSurfaceVariant else event.kind.tint
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).alpha(if (ended) 0.6f else 1f)
            .background(tint.copy(alpha = 0.09f), RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onClick),
    ) {
        Column(Modifier.width(64.dp).padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(scheduleTimeText(event.start), style = MaterialTheme.typography.bodyMedium)
            Text(event.end?.let(::scheduleTimeText) ?: stringResource(R.string.schedule_deadline),
                style = if (event.end == null) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant)
        }
        Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 8.dp).background(scheme.onSurface.copy(alpha = 0.12f)))
        Column(Modifier.weight(1f).padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(scheduleText(event.title), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(event.kind.titleRes), Modifier.background(tint.copy(alpha = 0.12f), CircleShape)
                    .padding(horizontal = 6.dp, vertical = 3.dp), color = tint, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
            event.subtitle?.takeIf { it.isNotEmpty() }?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            event.location?.takeIf { it.isNotEmpty() }?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ScheduleCurrentTimeIndicator() {
    val description = stringResource(R.string.schedule_current_time)
    Row(Modifier.fillMaxWidth().height(8.dp).semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(Color.Red, CircleShape))
        Box(Modifier.weight(1f).height(2.dp).background(Color.Red, RoundedCornerShape(1.dp)))
    }
}

private val customScheduleEventSaver = Saver<CustomScheduleEvent?, Any>(
    save = { event ->
        if (event == null) false
        else arrayListOf(
            event.id,
            event.title,
            event.start.toEpochMilli(),
            event.end.toEpochMilli(),
            event.location,
            event.notes,
        )
    },
    restore = { saved ->
        val list = saved as? List<*> ?: return@Saver null
        CustomScheduleEvent(
            id = list[0] as String,
            title = list[1] as String,
            start = Instant.ofEpochMilli(list[2] as Long),
            end = Instant.ofEpochMilli(list[3] as Long),
            location = list[4] as String?,
            notes = list[5] as String?,
        )
    },
)
