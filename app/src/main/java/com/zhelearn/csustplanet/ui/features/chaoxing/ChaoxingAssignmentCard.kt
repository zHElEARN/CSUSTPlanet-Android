package com.zhelearn.csustplanet.ui.features.chaoxing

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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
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
import java.time.Instant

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
                    AssignmentBadge(assignment.status.displayName(), scheme.onSurfaceVariant, scheme.surfaceContainerHighest)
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
    val remaining = deadline - now.toEpochMilli()
    val (foreground, background) = when {
        assignment.isCompleted -> scheme.onSurfaceVariant to scheme.surfaceContainerHighest
        remaining < DateUtils.DAY_IN_MILLIS -> scheme.onErrorContainer to scheme.errorContainer
        remaining < 2 * DateUtils.DAY_IN_MILLIS -> scheme.onTertiaryContainer to scheme.tertiaryContainer
        remaining < 3 * DateUtils.DAY_IN_MILLIS -> scheme.onSecondaryContainer to scheme.secondaryContainer
        else -> scheme.onPrimaryContainer to scheme.primaryContainer
    }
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
            color = if (!assignment.isCompleted && remaining < DateUtils.DAY_IN_MILLIS) {
                scheme.error
            } else {
                scheme.onSurfaceVariant
            },
        )
        AssignmentBadge(
            DateUtils.getRelativeTimeSpanString(deadline, now.toEpochMilli(), DateUtils.MINUTE_IN_MILLIS).toString(),
            foreground,
            background,
        )
    }
}

@Composable
private fun AssignmentBadge(text: String, foreground: Color, background: Color) {
    Surface(shape = CircleShape, color = background, contentColor = foreground) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}
