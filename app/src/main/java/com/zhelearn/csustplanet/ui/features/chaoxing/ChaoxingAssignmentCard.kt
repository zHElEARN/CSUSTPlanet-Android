package com.zhelearn.csustplanet.ui.features.chaoxing

import android.icu.text.RelativeDateTimeFormatter
import android.icu.text.RelativeDateTimeFormatter.Direction
import android.icu.text.RelativeDateTimeFormatter.RelativeUnit
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.chaoxing.AssignmentRecord
import com.zhelearn.csustplanet.ui.components.RelativeDateBadge
import com.zhelearn.csustplanet.ui.components.RelativeDateStyle
import java.time.Instant
import java.time.Period
import java.time.ZoneId
import kotlin.math.abs

@Composable
internal fun ChaoxingAssignmentCard(
    assignment: AssignmentRecord,
    now: Instant,
    onOpen: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SubcomposeAsyncImage(
                model = assignment.iconUrl,
                contentDescription = null,
                modifier = Modifier.size(40.dp).clip(MaterialTheme.shapes.small),
                contentScale = ContentScale.Crop,
                loading = { AssignmentIcon() },
                error = { AssignmentIcon() },
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        assignment.title,
                        modifier = Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    RelativeDateBadge(
                        text = assignment.status.displayName(),
                        style = RelativeDateStyle.Secondary,
                    )
                }
                Text(
                    assignment.courseName,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                AssignmentDeadline(assignment, now)
            }
        }
    }
}

@Composable
private fun AssignmentIcon() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.AssignmentTurnedIn, contentDescription = null)
        }
    }
}

@Composable
private fun AssignmentDeadline(assignment: AssignmentRecord, now: Instant) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val deadline = assignment.deadlineMillis
    if (deadline == null) {
        Text(
            stringResource(R.string.chaoxing_no_deadline),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
        return
    }
    val style = RelativeDateStyle.assignment(deadline - now.toEpochMilli(), assignment.isCompleted)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            DateUtils.formatDateTime(
                context,
                deadline,
                DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_SHOW_TIME,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = if (style == RelativeDateStyle.Overdue || style == RelativeDateStyle.Today) {
                scheme.error
            } else {
                scheme.onSurfaceVariant
            },
        )
        RelativeDateBadge(relativeDeadline(deadline, now), style)
    }
}

private fun relativeDeadline(deadlineMillis: Long, now: Instant): String {
    val nowMillis = now.toEpochMilli()
    val duration = abs(deadlineMillis - nowMillis)
    if (duration < DateUtils.WEEK_IN_MILLIS) {
        return DateUtils.getRelativeTimeSpanString(deadlineMillis, nowMillis, DateUtils.MINUTE_IN_MILLIS).toString()
    }

    val zone = ZoneId.systemDefault()
    val today = now.atZone(zone).toLocalDate()
    val deadline = Instant.ofEpochMilli(deadlineMillis).atZone(zone).toLocalDate()
    val period = Period.between(minOf(today, deadline), maxOf(today, deadline))
    val (count, unit) = when {
        period.years > 0 -> period.years.toDouble() to RelativeUnit.YEARS
        period.months > 0 -> period.months.toDouble() to RelativeUnit.MONTHS
        else -> (duration / DateUtils.WEEK_IN_MILLIS).toDouble() to RelativeUnit.WEEKS
    }
    val direction = if (deadlineMillis < nowMillis) Direction.LAST else Direction.NEXT
    return RelativeDateTimeFormatter.getInstance().format(count, direction, unit)
}
