package com.zhelearn.csustplanet.ui.features.exams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.EventSeat
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.exams.ExamRecord
import com.zhelearn.csustplanet.ui.components.RelativeDateBadge
import com.zhelearn.csustplanet.ui.components.RelativeDateStyle
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@Composable
internal fun ExamCard(exam: ExamRecord, now: Instant, zone: ZoneId) {
    val finished = now.isAfter(Instant.ofEpochMilli(exam.endsAtMillis))
    val scheme = MaterialTheme.colorScheme
    val detailsColor = if (finished) scheme.onSurfaceVariant else scheme.onSurface
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow, contentColor = detailsColor),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = exam.courseName,
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val daysLeft = ChronoUnit.DAYS.between(
                    now.atZone(zone).toLocalDate(),
                    Instant.ofEpochMilli(exam.startsAtMillis).atZone(zone).toLocalDate(),
                )
                ExamStatusBadge(finished, daysLeft)
            }
            HorizontalDivider()
            ExamDetail(Icons.Outlined.AccessTime, exam.examTime)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ExamDetail(Icons.Outlined.LocationOn, exam.examRoom)
                if (exam.seatNumber.isNotEmpty()) {
                    ExamDetail(
                        Icons.Outlined.EventSeat,
                        stringResource(R.string.exam_schedule_seat_number, exam.seatNumber),
                    )
                }
            }
            if (exam.teacher.isNotEmpty()) {
                ExamDetail(Icons.Outlined.Person, exam.teacher)
            }
            if (exam.admissionTicketNumber.isNotEmpty()) {
                ExamDetail(
                    Icons.Outlined.ConfirmationNumber,
                    stringResource(R.string.exam_schedule_admission_ticket, exam.admissionTicketNumber),
                )
            }
            if (exam.remarks.isNotEmpty()) {
                ExamDetail(Icons.AutoMirrored.Outlined.Notes, exam.remarks, isNote = true)
            }
        }
    }
}

@Composable
private fun ExamDetail(icon: ImageVector, text: String, isNote: Boolean = false) {
    val typography = MaterialTheme.typography
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = color)
        if (isNote) {
            Text(text, style = typography.bodySmall, color = color)
        } else {
            Text(text, style = typography.bodyMedium)
        }
    }
}

@Composable
private fun ExamStatusBadge(finished: Boolean, daysLeft: Long) {
    val style = if (finished) {
        RelativeDateStyle.Secondary
    } else {
        RelativeDateStyle.scheduled(daysLeft)
    }
    val text = when {
        finished -> stringResource(R.string.exam_schedule_finished)
        daysLeft == 0L -> stringResource(R.string.exam_schedule_today)
        daysLeft == 1L -> stringResource(R.string.exam_schedule_tomorrow)
        daysLeft == 2L -> stringResource(R.string.exam_schedule_day_after_tomorrow)
        else -> stringResource(R.string.exam_schedule_days_left, daysLeft)
    }
    RelativeDateBadge(text, style)
}
