package com.zhelearn.csustplanet.ui.features.schedule

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R

@Composable
internal fun CourseScheduleRemarks(remarks: List<String>) {
    if (remarks.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Outlined.Info, contentDescription = stringResource(R.string.course_schedule_remarks))
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(min = 240.dp, max = 300.dp).heightIn(max = 400.dp),
        ) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text(stringResource(R.string.course_schedule_remarks),
                    modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.titleSmall)
                HorizontalDivider()
                remarks.forEachIndexed { index, remark ->
                    Text(remark, modifier = Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.bodyMedium)
                    if (index < remarks.lastIndex) HorizontalDivider()
                }
            }
        }
    }
}
