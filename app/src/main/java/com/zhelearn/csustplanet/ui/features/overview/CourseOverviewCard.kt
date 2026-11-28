package com.zhelearn.csustplanet.ui.features.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.schedule.ScheduledOccurrence
import com.zhelearn.csustplanet.data.schedule.schoolSectionTimes
import com.zhelearn.csustplanet.ui.features.schedule.courseColors

@Composable
internal fun CourseOverviewCard(
    state: OverviewState,
    onOpenSchedule: () -> Unit,
    onSelectCourse: (ScheduledOccurrence) -> Unit,
) {
    val scheduleCourses = state.activeSchedule?.data?.courses.orEmpty()
    val colors = remember(scheduleCourses) { courseColors(scheduleCourses) }
    Card(onClick = onOpenSchedule, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.overview_my_schedule), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(state.activeSchedule?.name ?: stringResource(R.string.overview_default_semester),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            when (val display = state.display) {
                CourseDisplay.Empty -> EmptyCourse(stringResource(R.string.course_schedule_empty))
                is CourseDisplay.BeforeSemester -> {
                    if (display.days > 7) EmptyCourse(holidayMessage(state.date.dayOfYear), stringResource(R.string.overview_semester_not_started))
                    else EmptyCourse(stringResource(R.string.overview_semester_not_started), stringResource(R.string.overview_semester_countdown, display.days))
                }
                CourseDisplay.AfterSemester -> EmptyCourse(stringResource(R.string.overview_semester_ended))
                is CourseDisplay.Today -> CourseRows(display.courses, colors, onSelectCourse)
                is CourseDisplay.Tomorrow -> {
                    val reason = stringResource(if (display.hadCoursesToday) R.string.overview_courses_finished else R.string.overview_no_courses_today)
                    if (display.courses.isEmpty()) {
                        EmptyCourse(
                            reason,
                            stringResource(R.string.overview_no_courses_tomorrow),
                            textStyle = MaterialTheme.typography.bodySmall,
                        )
                    } else {
                        TomorrowPreviewStatus(reason, display.courses.size)
                        CourseRows(display.courses, colors, onSelectCourse)
                    }
                }
            }
        }
    }
}

@Composable
private fun TomorrowPreviewStatus(reason: String, courseCount: Int) {
    val colors = MaterialTheme.colorScheme
    val title = stringResource(R.string.overview_tomorrow_preview_title)
    val countPrefix = stringResource(R.string.overview_tomorrow_course_count_prefix)
    val countSuffix = stringResource(R.string.overview_tomorrow_course_count_suffix)
    Text(
        text = buildAnnotatedString {
            append(reason)
            append(' ')
            withStyle(SpanStyle(color = colors.error)) { append(title) }
            append(countPrefix)
            append(' ')
            withStyle(SpanStyle(color = colors.primary)) { append(courseCount.toString()) }
            append(' ')
            append(countSuffix)
        },
        style = MaterialTheme.typography.bodySmall,
        color = colors.onSurface,
    )
}

@Composable
private fun EmptyCourse(
    text: String,
    subtitle: String? = null,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text, style = textStyle, textAlign = TextAlign.Center)
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
    }
}

@Composable
private fun CourseRows(courses: List<OverviewCourse>, colors: Map<String, Color>, onSelect: (ScheduledOccurrence) -> Unit) {
    val times = remember { schoolSectionTimes() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        courses.forEach { item ->
            val course = item.occurrence.course
            val session = item.occurrence.session
            val color = colors.getValue(course.name)
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).clickable { onSelect(item.occurrence) },
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.width(4.dp).fillMaxHeight().background(color, RoundedCornerShape(2.dp)))
                Surface(shape = MaterialTheme.shapes.medium, color = color.copy(alpha = 0.1f), modifier = Modifier.weight(1f)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(course.name, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (item.isCurrent) Text(stringResource(R.string.overview_course_current), style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                            val classroom = session.classroom ?: stringResource(R.string.course_schedule_no_classroom)
                            val details = listOfNotNull(classroom, course.teacher?.takeIf { it.isNotEmpty() }).joinToString(" · ")
                            Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (session.start >= 1 && session.end >= session.start && session.end <= times.size) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(times[session.start - 1].start, style = MaterialTheme.typography.bodyMedium)
                                Text(times[session.end - 1].end, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun holidayMessage(dayOfYear: Int): String {
    val messages = androidx.compose.ui.res.stringArrayResource(R.array.overview_holiday_messages)
    return messages[dayOfYear % messages.size]
}
