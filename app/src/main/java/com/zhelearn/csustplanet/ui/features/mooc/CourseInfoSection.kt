package com.zhelearn.csustplanet.ui.features.mooc

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.mooc.CourseRecord

@Composable
internal fun CourseInfoSection(course: CourseRecord, open: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            InfoRow(stringResource(R.string.mooc_course_name), course.name)
            course.number?.let { InfoRow(stringResource(R.string.mooc_course_number), it) }
            course.department?.let { InfoRow(stringResource(R.string.mooc_department), it) }
            course.teacher?.let { InfoRow(stringResource(R.string.mooc_teacher), it) }
            TextButton(onClick = open, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.mooc_open_web))
            }
        }
    }
}
