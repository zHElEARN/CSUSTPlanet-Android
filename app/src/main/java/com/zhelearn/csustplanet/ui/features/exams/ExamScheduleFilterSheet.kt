package com.zhelearn.csustplanet.ui.features.exams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zhelearn.csustkit.SemesterType
import com.zhelearn.csustplanet.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExamScheduleFilterSheet(
    state: ExamScheduleUiState,
    snackbarHost: SnackbarHostState,
    onDismiss: () -> Unit,
    onApply: () -> Unit,
    onRefreshSemesters: () -> Unit,
    onSelectSemester: (String?) -> Unit,
    onSelectType: (SemesterType?) -> Unit,
) {
    val defaultSemester = stringResource(R.string.exam_schedule_default_semester)
    val allTypes = stringResource(R.string.exam_schedule_all_types)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Box(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.exam_schedule_filter),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                )
                Column {
                    ExamFilterMenu(
                        label = stringResource(R.string.exam_schedule_semester),
                        options = listOf(null) + state.availableSemesters,
                        selected = state.selectedSemester,
                        optionLabel = { it ?: defaultSemester },
                        onSelect = onSelectSemester,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onRefreshSemesters, enabled = !state.isLoadingSemesters) {
                            Text(stringResource(R.string.exam_schedule_refresh_semesters))
                        }
                        if (state.isLoadingSemesters) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        }
                    }
                }
                ExamFilterMenu(
                    label = stringResource(R.string.exam_schedule_type),
                    options = listOf(null) + SemesterType.entries,
                    selected = state.selectedType,
                    optionLabel = { it?.displayName() ?: allTypes },
                    onSelect = onSelectType,
                )
                Button(onClick = onApply, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.exam_schedule_apply_filter))
                }
            }
            SnackbarHost(hostState = snackbarHost, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> ExamFilterMenu(
    label: String,
    options: List<T?>,
    selected: T?,
    optionLabel: (T?) -> String,
    onSelect: (T?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = optionLabel(selected),
            onValueChange = {},
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option)) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}
