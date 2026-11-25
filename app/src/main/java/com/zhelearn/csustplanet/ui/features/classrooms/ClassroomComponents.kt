package com.zhelearn.csustplanet.ui.features.classrooms

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R

private val green = Color(0xFF278447)
private val red = Color(0xFFC83D4D)

@Composable
internal fun ClassroomCard(room: ClassroomAvailability, selection: IntRange, open: () -> Unit) {
    val free = room.isAvailable(selection)
    val range = room.freeRange(selection)
    val summary = when {
        range == null -> stringResource(R.string.classroom_occupied_summary)
        range == 1..room.sectionCount -> stringResource(R.string.classroom_all_day_free)
        else -> stringResource(R.string.classroom_continuous_free, sectionLabel(range))
    }
    Card(onClick = open, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(room.id, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Icon(if (free) Icons.Outlined.CheckCircle else Icons.Outlined.Cancel, null, tint = if (free) green else red, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(if (free) R.string.classroom_free else R.string.classroom_occupied), color = if (free) green else red, style = MaterialTheme.typography.labelSmall)
            }
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ClassroomSectionStrip(room, selection, showNumbers = true)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.classroom_today_free, room.freeCount), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.classroom_detail), style = MaterialTheme.typography.bodySmall)
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
internal fun ClassroomSectionStrip(room: ClassroomAvailability, selection: IntRange? = null, showNumbers: Boolean = false, showLabels: Boolean = false) {
    val occupied = room.occupied
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        (1..room.sectionCount).forEach { section ->
            val selected = selection?.contains(section) == true
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (showNumbers || showLabels) Text("$section", style = MaterialTheme.typography.labelSmall,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                Box(Modifier.fillMaxWidth().height(12.dp).then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier).padding(3.dp)
                    .background(if (section in occupied) red.copy(alpha = 0.7f) else green.copy(alpha = 0.75f), CircleShape))
                if (showLabels) Text(stringResource(if (section in occupied) R.string.classroom_class_short else R.string.classroom_free_short),
                    style = MaterialTheme.typography.labelSmall, color = if (section in occupied) MaterialTheme.colorScheme.onSurfaceVariant else green)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ClassroomFilterSheet(state: ClassroomState, onWeek: (Int) -> Unit, onDay: (Int) -> Unit,
    onStart: (Int) -> Unit, onEnd: (Int) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.classroom_filter_title), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.classroom_date), style = MaterialTheme.typography.titleSmall)
            FilterDropdown(stringResource(R.string.classroom_week_label), state.week, (1..state.weekCount).toList(), { stringResource(R.string.classroom_week, it) }, onWeek)
            FilterDropdown(stringResource(R.string.classroom_day), state.day, weekdays, { dayName(it) }, onDay)
            Text(stringResource(R.string.classroom_section_range), style = MaterialTheme.typography.titleSmall)
            FilterDropdown(stringResource(R.string.classroom_start_section), state.start, (1..state.sectionCount).toList(), { sectionLabel(it..it) }, onStart)
            FilterDropdown(stringResource(R.string.classroom_end_section), state.end, (1..state.sectionCount).toList(), { sectionLabel(it..it) }, onEnd)
            Text(stringResource(R.string.classroom_filter_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.classroom_done)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> FilterDropdown(label: String, selected: T, options: List<T>, labelOf: @Composable (T) -> String, onSelect: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded, { expanded = it }) {
        OutlinedTextField(labelOf(selected), {}, Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            readOnly = true, label = { Text(label) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) })
        ExposedDropdownMenu(expanded, { expanded = false }, modifier = Modifier.heightIn(max = 300.dp)) {
            options.forEach { option -> DropdownMenuItem(text = { Text(labelOf(option)) }, onClick = { onSelect(option); expanded = false }) }
        }
    }
}
