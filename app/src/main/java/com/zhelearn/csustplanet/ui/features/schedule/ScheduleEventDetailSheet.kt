package com.zhelearn.csustplanet.ui.features.schedule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.schedule.ScheduleEvent
import com.zhelearn.csustplanet.data.schedule.ScheduleEventDetail
import com.zhelearn.csustplanet.data.schedule.ScheduleText
import com.zhelearn.csustplanet.ui.components.LabelValueRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScheduleEventDetailSheet(event: ScheduleEvent, onDismiss: () -> Unit) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.schedule_detail), Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.schedule_close)) }
            }
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(event.kind.titleRes), color = event.kind.tint, style = MaterialTheme.typography.labelLarge)
                    Text(scheduleText(event.title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    event.subtitle?.takeIf { it.isNotEmpty() }?.let {
                        Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    }
                    event.location?.takeIf { it.isNotEmpty() }?.let {
                        Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            val times = if (event.end == null) {
                listOf(ScheduleEventDetail(R.string.schedule_deadline, ScheduleText.Date(event.start)))
            } else {
                listOf(
                    ScheduleEventDetail(R.string.schedule_detail_start, ScheduleText.Date(event.start)),
                    ScheduleEventDetail(R.string.schedule_detail_end, ScheduleText.Date(event.end)),
                )
            }
            ScheduleDetailSection(stringResource(R.string.schedule_detail_time), times)
            if (event.details.isNotEmpty()) {
                ScheduleDetailSection(stringResource(R.string.schedule_detail_information), event.details)
            }
        }
    }
}

@Composable
private fun ScheduleDetailSection(title: String, rows: List<ScheduleEventDetail>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, Modifier.padding(start = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary)
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            rows.forEachIndexed { index, row ->
                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                LabelValueRow(stringResource(row.labelRes), scheduleText(row.value), Modifier.padding(horizontal = 16.dp, vertical = 14.dp))
            }
        }
    }
}
