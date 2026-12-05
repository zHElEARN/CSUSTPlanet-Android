package com.zhelearn.csustplanet.widget.schedule

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.Action
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.zhelearn.csustplanet.MainActivity
import com.zhelearn.csustplanet.R
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

internal const val OPEN_COURSE_SCHEDULE_WIDGET = "com.zhelearn.csustplanet.OPEN_COURSE_SCHEDULE_WIDGET"
internal const val SEMESTER_START_THRESHOLD_DAYS = 7

internal val widgetPanelVerticalPadding = 10.dp
internal val widgetPanelHorizontalPadding = 12.dp
internal val widgetDividerPadding = 4.dp
internal val widgetDividerHeight = 1.dp

internal val widgetAccentRed = ColorProvider(Color(0xFFD93025), Color(0xFFFF6961))
internal val widgetSubtleDivider = ColorProvider(Color(0x22000000), Color(0x28FFFFFF))
internal val widgetFallbackCourseColor = Color(0xFF8E8E93)

private val EARLY_REFERENCE_WINDOW: Duration = Duration.ofSeconds(5)

internal data class WidgetRenderTrigger(
    val revision: Long = 0L,
    val referenceTime: Instant = Instant.EPOCH,
) {
    fun resolveNow(actualNow: Instant = Instant.now()): Instant {
        if (!referenceTime.isAfter(actualNow)) return actualNow
        val ahead = Duration.between(actualNow, referenceTime)
        return if (ahead <= EARLY_REFERENCE_WINDOW) referenceTime else actualNow
    }
}

internal sealed interface CourseWidgetHeaderStatus {
    data object BeforeSemester : CourseWidgetHeaderStatus
    data class InSemester(val week: Int) : CourseWidgetHeaderStatus
    data object AfterSemester : CourseWidgetHeaderStatus
}

internal fun openCourseScheduleAction(context: Context): Action = actionStartActivity(
    Intent(context, MainActivity::class.java)
        .setAction(OPEN_COURSE_SCHEDULE_WIDGET)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
)

@Composable
internal fun CourseWidgetDivider() {
    Box(GlanceModifier.fillMaxWidth().padding(vertical = widgetDividerPadding)) {
        Box(GlanceModifier.fillMaxWidth().height(widgetDividerHeight).background(widgetSubtleDivider)) {}
    }
}

@Composable
internal fun CourseWidgetHeader(
    context: Context,
    title: String,
    date: LocalDate,
    scheduleName: String?,
    headerStatus: CourseWidgetHeaderStatus,
    compact: Boolean,
    width: Dp,
    fontScale: Float,
) {
    val colors = GlanceTheme.colors
    val weekdayText = weekdayShortText(context, date)
    val statusText = when (headerStatus) {
        CourseWidgetHeaderStatus.BeforeSemester -> context.getString(R.string.overview_semester_not_started)
        CourseWidgetHeaderStatus.AfterSemester -> context.getString(R.string.overview_semester_ended)
        is CourseWidgetHeaderStatus.InSemester -> context.getString(R.string.schedule_course_week, headerStatus.week)
    }
    val statusColor = when (headerStatus) {
        is CourseWidgetHeaderStatus.InSemester -> colors.onSurface
        else -> colors.onSurfaceVariant
    }

    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (!compact) {
            val scheduleLabel = scheduleName ?: context.getString(R.string.overview_default_semester)
            val estimatedScheduleWidth = estimateTextWidthDp(scheduleLabel, 13f * fontScale)
            val fixedWidth = widgetPanelHorizontalPadding * 2 +
                estimateTextWidthDp(title, 14f * fontScale) +
                estimateTextWidthDp(weekdayText, 14f * fontScale) +
                estimateTextWidthDp(statusText, 14f * fontScale) +
                16.dp
            val availableForSchedule = (width - fixedWidth).coerceAtLeast(0.dp)
            val constrainScheduleName = estimatedScheduleWidth > availableForSchedule

            Row(
                modifier = GlanceModifier.defaultWeight().padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = TextStyle(color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
                Spacer(GlanceModifier.width(5.dp))
                Text(
                    text = scheduleLabel,
                    modifier = if (constrainScheduleName) {
                        GlanceModifier.defaultWeight().padding(end = 5.dp)
                    } else {
                        GlanceModifier.padding(end = 5.dp)
                    },
                    style = TextStyle(color = colors.onSurfaceVariant, fontSize = 13.sp),
                    maxLines = 1,
                )
                Text(
                    text = weekdayText,
                    style = TextStyle(color = widgetAccentRed, fontSize = 14.sp),
                    maxLines = 1,
                )
            }
        } else {
            Text(
                text = weekdayText,
                style = TextStyle(color = widgetAccentRed, fontSize = 14.sp),
                maxLines = 1,
            )
            Spacer(GlanceModifier.defaultWeight())
        }
        Text(
            text = statusText,
            style = TextStyle(color = statusColor, fontSize = 14.sp),
            maxLines = 1,
        )
    }
}

@Composable
internal fun CourseWidgetEmptyState(context: Context) {
    val colors = GlanceTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = context.getString(R.string.course_schedule_empty),
            style = TextStyle(color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        Text(
            text = context.getString(R.string.course_widget_empty_hint),
            modifier = GlanceModifier.padding(top = 3.dp),
            style = TextStyle(color = colors.onSurfaceVariant, fontSize = 11.sp, textAlign = TextAlign.Center),
            maxLines = 2,
        )
    }
}

@Composable
internal fun CourseWidgetBeforeSemester(context: Context, date: LocalDate, daysUntilStart: Int) {
    val colors = GlanceTheme.colors
    val subtitle = if (daysUntilStart > SEMESTER_START_THRESHOLD_DAYS) {
        val messages = context.resources.getStringArray(R.array.overview_holiday_messages)
        messages[date.dayOfYear % messages.size]
    } else {
        context.getString(R.string.overview_semester_countdown, daysUntilStart)
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = context.getString(R.string.overview_semester_not_started),
            style = TextStyle(color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        Spacer(GlanceModifier.height(4.dp))
        Text(
            text = subtitle,
            style = TextStyle(color = colors.onSurfaceVariant, fontSize = 12.sp, textAlign = TextAlign.Center),
            maxLines = 2,
        )
    }
}

@Composable
internal fun CourseWidgetAfterSemester(context: Context) {
    Text(
        text = context.getString(R.string.overview_semester_ended),
        style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold),
        maxLines = 1,
    )
}

internal fun weekdayShortText(context: Context, date: LocalDate): String {
    val weekdays = context.resources.getStringArray(R.array.course_widget_weekdays)
    val index = when (date.dayOfWeek) {
        DayOfWeek.SUNDAY -> 0
        DayOfWeek.MONDAY -> 1
        DayOfWeek.TUESDAY -> 2
        DayOfWeek.WEDNESDAY -> 3
        DayOfWeek.THURSDAY -> 4
        DayOfWeek.FRIDAY -> 5
        DayOfWeek.SATURDAY -> 6
    }
    return weekdays[index]
}

internal fun estimateTextWidthDp(text: String, fontSizeSp: Float): Dp {
    var width = 0f
    text.forEach { ch ->
        width += when {
            ch == ' ' || ch == '-' || ch == '.' -> fontSizeSp * 0.34f
            ch.code <= 0x7F -> fontSizeSp * 0.54f
            else -> fontSizeSp
        }
    }
    return width.dp
}
