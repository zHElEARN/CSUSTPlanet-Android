package com.zhelearn.csustplanet.ui.features.mooc

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.mooc.MoocAssignmentRecord
import com.zhelearn.csustplanet.ui.components.EmptyState
import com.zhelearn.csustplanet.ui.components.RelativeDateBadge
import com.zhelearn.csustplanet.ui.components.RelativeDateStyle
import com.zhelearn.csustplanet.ui.components.accentColor
import com.zhelearn.csustplanet.ui.components.relativeDateText
import com.zhelearn.csustplanet.ui.components.LabelValueRow
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun AssignmentSection(
    presentation: AssignmentPresentation,
    title: String,
    now: Long,
    loading: Boolean = false,
    refresh: (() -> Unit)? = null,
    showEmpty: Boolean = false,
    openCourse: (() -> Unit)? = null,
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val assignments = presentation.all
    val available = presentation.submittable
    val displayed = if (showAll) assignments else available
    val expansion = stringResource(if (expanded) R.string.grades_semester_expanded else R.string.grades_semester_collapsed)

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.weight(1f).then(
                        if (openCourse != null) Modifier.clickable(role = Role.Button) { expanded = !expanded }
                            .semantics { stateDescription = expansion }
                        else Modifier,
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (openCourse != null) {
                        Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                    }
                    if (refresh != null) {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        if (loading) CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), strokeWidth = 2.dp)
                        else IconButton(onClick = refresh) { Icon(Icons.Outlined.Refresh, stringResource(R.string.mooc_refresh)) }
                        Spacer(Modifier.weight(1f))
                    } else {
                        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(stringResource(R.string.mooc_assignment_total, assignments.size), style = MaterialTheme.typography.bodySmall)
                        Text(stringResource(R.string.mooc_assignment_submittable, available.size), style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (openCourse != null) TextButton(onClick = openCourse) { Text(stringResource(R.string.mooc_open_course)) }
            }
            if (expanded) {
                if (showEmpty && displayed.isEmpty()) {
                    HorizontalDivider()
                    EmptyState(R.string.mooc_assignments_empty, Modifier.fillMaxWidth().height(100.dp))
                }
                displayed.forEach { assignment ->
                    HorizontalDivider()
                    AssignmentInfo(assignment, now)
                }
                if (available.size < assignments.size || showAll) {
                    HorizontalDivider()
                    TextButton(onClick = { showAll = !showAll }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(if (showAll) R.string.mooc_only_submittable else R.string.mooc_show_all))
                        Spacer(Modifier.width(6.dp))
                        Icon(if (showAll) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AssignmentInfo(assignment: MoocAssignmentRecord, now: Long) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(assignment.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 2)
            val icon = if (assignment.submitted) Icons.Outlined.CheckCircle else if (assignment.canSubmit) Icons.Outlined.RadioButtonUnchecked else Icons.Outlined.Cancel
            val color = if (assignment.submitted) Color(0xFF278447) else if (assignment.canSubmit) Color(0xFFB9610C) else MaterialTheme.colorScheme.error
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        }
        InfoRow(stringResource(R.string.mooc_publisher), assignment.publisher)
        DateRow(stringResource(R.string.mooc_start), assignment.start, RelativeDateStyle.Secondary, now)
        DateRow(stringResource(R.string.mooc_deadline), assignment.deadline, RelativeDateStyle.assignment(assignment.deadline - now, assignment.submitted), now)
    }
}

@Composable
internal fun InfoRow(label: String, value: String) {
    LabelValueRow(
        label = label,
        value = value,
        labelColor = MaterialTheme.colorScheme.onSurface,
        valueColor = MaterialTheme.colorScheme.onSurface,
        labelStyle = MaterialTheme.typography.bodySmall,
        valueStyle = MaterialTheme.typography.bodySmall,
        horizontalGap = 8,
    )
}

@Composable
private fun DateRow(label: String, date: Long, style: RelativeDateStyle, now: Long) {
    val configuration = LocalConfiguration.current
    val locale = configuration.locales[0] ?: Locale.ROOT
    val formatted = remember(date, locale) {
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "yyyyMdjm")
        DateTimeFormatter.ofPattern(pattern, locale).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(date))
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(formatted, style = MaterialTheme.typography.bodySmall, color = style.accentColor())
            RelativeDateBadge(relativeDateText(Instant.ofEpochMilli(date), Instant.ofEpochMilli(now), locale), style)
        }
    }
}
