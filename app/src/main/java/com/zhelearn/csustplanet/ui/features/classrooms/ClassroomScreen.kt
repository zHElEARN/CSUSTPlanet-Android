package com.zhelearn.csustplanet.ui.features.classrooms

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhelearn.csustkit.Campus
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.EmptyState
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.SearchField
import com.zhelearn.csustplanet.ui.components.SnackbarMessage
import com.zhelearn.csustplanet.ui.components.centeredContentWidth
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ClassroomScreen(state: ClassroomState, onBack: () -> Unit, onQuery: (Campus) -> Unit,
    onWeek: (Int) -> Unit, onDay: (Int) -> Unit, onStart: (Int) -> Unit, onEnd: (Int) -> Unit,
    onSearch: (String) -> Unit, onScope: (Boolean) -> Unit, clearError: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<ClassroomAvailability?>(null) }
    val host = remember { SnackbarHostState() }
    val rooms = state.rooms
    val visible = state.visibleRooms
    SnackbarMessage(host, state.error, clearError)
    Scaffold(topBar = {
        PageTopAppBar(stringResource(R.string.classroom_title), onBack) {
            Box {
                IconButton(onClick = { menu = true }, enabled = !state.loading) {
                    if (state.loading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Outlined.MoreVert, stringResource(R.string.classroom_load))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    listOf(Campus.JINPENLING, Campus.YUNTANG).forEach { campus ->
                        DropdownMenuItem(text = { Text(stringResource(R.string.classroom_load_campus, campus.displayName())) },
                            onClick = { menu = false; onQuery(campus) })
                    }
                }
            }
        }
    }, snackbarHost = { SnackbarHost(host) }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .centeredContentWidth(),
        ) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                AssistChip(onClick = { filter = true }, label = { Text(stringResource(R.string.classroom_filter)) }, leadingIcon = { Icon(Icons.Outlined.Tune, null) })
                ChoiceMenu(stringResource(R.string.classroom_week, state.week), (1..state.weekCount).toList(), { stringResource(R.string.classroom_week, it) }, onWeek)
                ChoiceMenu(dayName(state.day), weekdays, { dayName(it) }, onDay)
                SectionMenu(state.sectionCount, state.selection, onStart, onEnd)
            }
            SearchField(state.search, onSearch, stringResource(R.string.classroom_search), Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            LazyVerticalGrid(columns = GridCells.Adaptive(280.dp), modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (rooms.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            listOf(false, true).forEachIndexed { index, occupied ->
                                SegmentedButton(selected = state.showOccupied == occupied, onClick = { onScope(occupied) }, shape = SegmentedButtonDefaults.itemShape(index, 2)) {
                                    Text(stringResource(if (occupied) R.string.classroom_all else R.string.classroom_free_only))
                                }
                            }
                        }
                        if (visible.isNotEmpty()) {
                            Text(stringResource(if (state.showOccupied) R.string.classroom_count_all else R.string.classroom_count_free, visible.size), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.classroom_legend), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (visible.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                    if (state.search.trim().isNotEmpty()) EmptyState(stringResource(R.string.classroom_search_empty_title), stringResource(R.string.classroom_search_empty, state.search), Modifier.fillMaxWidth().height(240.dp))
                    else EmptyState(stringResource(R.string.classroom_empty), stringResource(R.string.classroom_empty_description), Modifier.fillMaxWidth().height(240.dp))
                }
                items(visible, key = { it.id }) { room -> ClassroomCard(room, state.selection) { selected = room } }
                if (visible.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.classroom_total, rooms.size), style = MaterialTheme.typography.bodySmall)
                        state.updatedAt?.let { Text(stringResource(R.string.classroom_updated, DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it))), style = MaterialTheme.typography.bodySmall) }
                        Text(stringResource(R.string.classroom_disclaimer), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    if (filter) ClassroomFilterSheet(state, onWeek, onDay, onStart, onEnd) { filter = false }
    selected?.let { ClassroomDetailSheet(it, state.selection, state.weekCount) { selected = null } }
}

@Composable
internal fun <T> ChoiceMenu(label: String, options: List<T>, labelOf: @Composable (T) -> String, onSelect: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        AssistChip(onClick = { expanded = true }, label = { Text(label) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) })
        DropdownMenu(expanded, { expanded = false }, modifier = Modifier.heightIn(max = 360.dp)) {
            options.forEach { option -> DropdownMenuItem(text = { Text(labelOf(option)) }, onClick = { expanded = false; onSelect(option) }) }
        }
    }
}

@Composable
private fun SectionMenu(count: Int, selection: IntRange, onStart: (Int) -> Unit, onEnd: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var choosingStart by remember { mutableStateOf<Boolean?>(null) }
    Box {
        AssistChip(onClick = { expanded = true }, label = { Text(sectionLabel(selection)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded || choosingStart != null) })
        DropdownMenu(expanded, { expanded = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.classroom_start_section)) }, onClick = { expanded = false; choosingStart = true })
            DropdownMenuItem(text = { Text(stringResource(R.string.classroom_end_section)) }, onClick = { expanded = false; choosingStart = false })
        }
        DropdownMenu(choosingStart != null, { choosingStart = null }, modifier = Modifier.heightIn(max = 360.dp)) {
            (1..count).forEach { section ->
                DropdownMenuItem(text = { Text(sectionLabel(section..section)) }, onClick = {
                    if (choosingStart == true) onStart(section) else onEnd(section)
                    choosingStart = null
                })
            }
        }
    }
}
