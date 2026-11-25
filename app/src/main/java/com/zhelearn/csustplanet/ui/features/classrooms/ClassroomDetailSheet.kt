package com.zhelearn.csustplanet.ui.features.classrooms

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.classrooms.ClassroomSession

private enum class DetailScope { Day, Week, Semester }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ClassroomDetailSheet(room: ClassroomAvailability, selection: IntRange, weekCount: Int, onDismiss: () -> Unit) {
    var week by rememberSaveable { mutableIntStateOf(room.week) }
    var day by rememberSaveable { mutableIntStateOf(room.day) }
    var scope by rememberSaveable { mutableStateOf(DetailScope.Day) }
    val scroll = rememberScrollState()
    LaunchedEffect(scope, week, day) { scroll.scrollTo(0) }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(room.id, style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.classroom_semester_sessions, room.allSessions.size), style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.classroom_done)) }
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                DetailScope.entries.forEachIndexed { index, option ->
                    SegmentedButton(selected = scope == option, onClick = { scope = option }, shape = SegmentedButtonDefaults.itemShape(index, DetailScope.entries.size)) {
                        Text(stringResource(when (option) { DetailScope.Day -> R.string.classroom_today; DetailScope.Week -> R.string.classroom_this_week; DetailScope.Semester -> R.string.classroom_semester }))
                    }
                }
            }
            Column(Modifier.weight(1f).verticalScroll(scroll).padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                if (scope != DetailScope.Semester) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        ChoiceMenu(stringResource(R.string.classroom_week, week), (1..weekCount).toList(), { stringResource(R.string.classroom_week, it) }) { week = it }
                        if (scope == DetailScope.Day) ChoiceMenu(dayName(day), weekdays, { dayName(it) }) { day = it }
                    }
                }
                when (scope) {
                    DetailScope.Day -> DailySchedule(room.on(week, day), selection)
                    DetailScope.Week -> {
                        Heading(stringResource(R.string.classroom_week_schedule, week), stringResource(R.string.classroom_view_day))
                        weekdays.forEach { weekday ->
                            val daily = room.on(week, weekday)
                            Card(onClick = { day = weekday; scope = DetailScope.Day }, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Heading(dayName(weekday), stringResource(R.string.classroom_free_count, daily.freeCount))
                                    ClassroomSectionStrip(daily, showLabels = true)
                                }
                            }
                        }
                    }
                    DetailScope.Semester -> weekdays.forEach { weekday ->
                        val sessions = room.allSessions.filter { it.day == weekday }.sortedWith(sessionOrder)
                        if (sessions.isNotEmpty()) {
                            Heading(dayName(weekday))
                            SessionsCard(sessions, showsWeeks = true)
                        }
                    }
                }
                Text(stringResource(R.string.classroom_detail_disclaimer), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun DailySchedule(room: ClassroomAvailability, selection: IntRange) {
    Heading(stringResource(R.string.classroom_daily_overview), stringResource(R.string.classroom_free_count, room.freeCount))
    Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) { ClassroomSectionStrip(room, selection, showLabels = true) } }
    Heading(stringResource(R.string.classroom_free_periods))
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (room.freeRanges.isEmpty()) Text(stringResource(R.string.classroom_no_free))
            room.freeRanges.forEach { range ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(sectionLabel(range), color = MaterialTheme.colorScheme.primary)
                    timeLabel(range)?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
    Heading(stringResource(R.string.classroom_schedule), stringResource(R.string.classroom_session_count, room.sessions.size))
    if (room.sessions.isEmpty()) Card(Modifier.fillMaxWidth()) { Text(stringResource(R.string.classroom_no_schedule), Modifier.padding(16.dp)) }
    else SessionsCard(room.sessions)
}

@Composable
private fun Heading(title: String, detail: String? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SessionsCard(sessions: List<ClassroomSession>, showsWeeks: Boolean = false) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            sessions.forEachIndexed { index, session ->
                if (index > 0) HorizontalDivider()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(sectionLabel(session.start..session.end), style = MaterialTheme.typography.bodyMedium)
                    timeLabel(session.start..session.end)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                SelectionContainer { Text(session.courseLabel) }
                if (showsWeeks) Text(weeksLabel(session.weeks), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
