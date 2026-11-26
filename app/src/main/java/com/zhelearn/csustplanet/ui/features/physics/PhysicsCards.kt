package com.zhelearn.csustplanet.ui.features.physics

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.physics.PhysicsCourse
import com.zhelearn.csustplanet.data.physics.PhysicsGrade
import com.zhelearn.csustplanet.ui.components.RelativeDateBadge
import com.zhelearn.csustplanet.ui.components.RelativeDateStyle
import com.zhelearn.csustplanet.ui.features.grades.gradeColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@Composable
internal fun PhysicsScheduleCard(course: PhysicsCourse) {
    val now = Instant.now()
    val zone = ZoneId.systemDefault()
    val finished = now.toEpochMilli() > course.end
    val days = ChronoUnit.DAYS.between(now.atZone(zone).toLocalDate(), Instant.ofEpochMilli(course.start).atZone(zone).toLocalDate())
    val badge = when { finished -> stringResource(R.string.physics_finished); days == 0L -> stringResource(R.string.physics_today); days == 1L -> stringResource(R.string.physics_tomorrow); else -> stringResource(R.string.physics_days_remaining, days) }
    val style = when { finished -> RelativeDateStyle.Secondary; days == 0L -> RelativeDateStyle.Today; days == 1L -> RelativeDateStyle.Tomorrow; else -> RelativeDateStyle.Upcoming }
    val locale = LocalConfiguration.current.locales[0] ?: java.util.Locale.ROOT
    val date = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", locale).withZone(zone).format(Instant.ofEpochMilli(course.start))
    val end = DateTimeFormatter.ofPattern("HH:mm", locale).withZone(zone).format(Instant.ofEpochMilli(course.end))
    val day = listOf("日", "一", "二", "三", "四", "五", "六")[course.day]
    Card(Modifier.fillMaxWidth().alpha(if (finished) 0.6f else 1f)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(course.name, style = MaterialTheme.typography.titleMedium, maxLines = 2,
                        color = if (finished) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                    Text(course.location, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RelativeDateBadge(badge, style)
                    RelativeDateBadge(stringResource(R.string.physics_batch, course.batch), if (finished) RelativeDateStyle.Secondary else RelativeDateStyle.Tomorrow)
                }
            }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.CalendarToday, null, Modifier.size(16.dp), tint = if (finished) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text("$date-$end", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                Icon(Icons.Outlined.CalendarToday, null, Modifier.size(16.dp), tint = if (finished) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF278447))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.physics_week_day, course.week, day), style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Person, null, Modifier.size(16.dp), tint = if (finished) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF7C4DCC)); Spacer(Modifier.width(6.dp))
                Text(course.teacher, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Icon(Icons.Outlined.Schedule, null, Modifier.size(16.dp), tint = if (finished) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFFB9610C)); Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.physics_hours, course.hours), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
internal fun PhysicsGradeCard(grade: PhysicsGrade) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(grade.item, style = MaterialTheme.typography.titleMedium, maxLines = 2)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                GradeItem(stringResource(R.string.physics_preview), grade.preview, Color(0xFF7C4DCC))
                GradeItem(stringResource(R.string.physics_operation), grade.operation, Color(0xFF2969C9))
                GradeItem(stringResource(R.string.physics_report), grade.report, Color(0xFF278447))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Star, null, tint = Color(0xFFA66A00), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.physics_total), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(grade.total.toString(), style = MaterialTheme.typography.titleLarge, color = gradeColors().score(grade.total.toDouble()))
            }
        }
    }
}
@Composable
private fun GradeItem(label: String, value: Long?, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value?.toString() ?: "-", style = MaterialTheme.typography.bodyLarge, color = if (value == null) MaterialTheme.colorScheme.onSurfaceVariant else color)
    }
}
