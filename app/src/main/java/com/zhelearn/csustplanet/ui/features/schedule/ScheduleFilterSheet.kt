package com.zhelearn.csustplanet.ui.features.schedule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.schedule.ScheduleEventKind

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScheduleFilterSheet(
    kinds: Set<ScheduleEventKind>,
    showsEnded: Boolean,
    onToggleKind: (ScheduleEventKind) -> Unit,
    onShowEnded: (Boolean) -> Unit,
    onRestore: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.schedule_filter), Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.schedule_filter_types), style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ScheduleEventKind.entries.forEach { kind ->
                    FilterChip(
                        selected = kind in kinds,
                        onClick = { onToggleKind(kind) },
                        label = { Text(stringResource(kind.titleRes)) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f),
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            selectedContainerColor = kind.tint.copy(alpha = 0.2f),
                            selectedLabelColor = kind.tint,
                        ),
                        border = null,
                    )
                }
            }
            Text(stringResource(R.string.schedule_filter_status), style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.schedule_show_ended), Modifier.weight(1f))
                Switch(checked = showsEnded, onCheckedChange = onShowEnded)
            }
            if (kinds.size != ScheduleEventKind.entries.size || !showsEnded) {
                TextButton(onClick = onRestore) { Text(stringResource(R.string.schedule_restore_all)) }
            }
        }
    }
}
