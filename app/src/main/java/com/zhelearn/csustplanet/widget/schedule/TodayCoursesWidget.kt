package com.zhelearn.csustplanet.widget.schedule

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.zhelearn.csustplanet.CSUSTPlanetApplication
import com.zhelearn.csustplanet.MainActivity
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.schedule.ActiveCourseSchedule
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal const val OPEN_COURSE_SCHEDULE_WIDGET = "com.zhelearn.csustplanet.OPEN_COURSE_SCHEDULE_WIDGET"
private const val TAG = "TodayCoursesWidget"

private const val MAX_VISIBLE_COURSES = 10
private val compactWidth = 140.dp
private val wideWidth = 244.dp
private val responsiveHeights = listOf(120.dp, 145.dp, 165.dp, 220.dp, 285.dp, 350.dp, 480.dp)
private val responsiveSizes = buildSet {
    responsiveHeights.forEach { height ->
        add(DpSize(compactWidth, height))
        add(DpSize(wideWidth, height))
    }
}

private val largeHeightThreshold = 285.dp
private val panelVerticalPadding = 10.dp
private val panelHorizontalPadding = 12.dp
private val dividerPadding = 4.dp
private val dividerHeight = 1.dp
private val rowSpacing = 4.dp
private val compactMinRowHeight = 46.dp
private val compactMaxRowHeight = 56.dp
private val wideMinRowHeight = 44.dp
private val wideMaxRowHeight = 56.dp

private val accentRed = ColorProvider(Color(0xFFD93025), Color(0xFFFF6961))
private val subtleDivider = ColorProvider(Color(0x22000000), Color(0x28FFFFFF))
private val fallbackCourseColor = Color(0xFF8E8E93)

private data class CourseListMetrics(
    val capacity: Int,
    val rowHeight: Dp,
)

private data class TodayWidgetLayout(
    val compact: Boolean,
    val large: Boolean,
    val width: Dp,
    val fontScale: Float,
    val bodyHeight: Dp,
) {
    fun listMetrics(reservedTopHeight: Dp = 0.dp): CourseListMetrics {
        val availableHeight = (bodyHeight - reservedTopHeight).coerceAtLeast(0.dp)
        val minHeight = (if (compact) compactMinRowHeight else wideMinRowHeight) * fontScale
        val maxHeight = (if (compact) compactMaxRowHeight else wideMaxRowHeight) * fontScale
        val capacity = ((availableHeight + rowSpacing) / (minHeight + rowSpacing))
            .toInt()
            .coerceIn(1, MAX_VISIBLE_COURSES)
        val rowHeight = ((availableHeight + rowSpacing) / capacity - rowSpacing)
            .coerceIn(0.dp, maxHeight)
        return CourseListMetrics(capacity = capacity, rowHeight = rowHeight)
    }
}

private fun calculateLayout(size: DpSize, fontScale: Float): TodayWidgetLayout {
    val compact = size.width < wideWidth
    val headerHeight = 20.dp * fontScale
    val bodyHeight = (size.height - panelVerticalPadding * 2 - headerHeight -
        dividerPadding * 2 - dividerHeight).coerceAtLeast(0.dp)
    return TodayWidgetLayout(
        compact = compact,
        large = !compact && size.height >= largeHeightThreshold,
        width = size.width,
        fontScale = fontScale,
        bodyHeight = bodyHeight,
    )
}

internal object TodayCoursesWidget : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*>? = null
    override val sizeMode = SizeMode.Responsive(responsiveSizes)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as CSUSTPlanetApplication
        app.ensureAlarmTasksInitialized()
        val schedules = app.courseScheduleRepository.activeCourseSchedule.catch { error ->
            Log.w(TAG, "Could not read active course schedule", error)
            emit(ActiveCourseSchedule(customId = null, name = null, data = null))
        }
        val triggers = app.todayCoursesWidgetCoordinator.renderTrigger
        val initialSchedule = schedules.first()
        val initialTrigger = triggers.value
        val initialSnapshot = TodayCoursesWidgetPlan.resolveSnapshot(initialSchedule, initialTrigger.resolveNow())
        val snapshotState = MutableStateFlow(initialSnapshot)

        coroutineScope {
            val collectJob = launch {
                combine(schedules, triggers) { active, trigger -> active to trigger }
                    .distinctUntilChanged()
                    .collect { (active, trigger) ->
                        if (active == initialSchedule && trigger == initialTrigger) return@collect
                        snapshotState.value = TodayCoursesWidgetPlan.resolveSnapshot(active, trigger.resolveNow())
                    }
            }
            try {
                provideContent {
                    val snapshot by snapshotState.collectAsState()
                    GlanceTheme {
                        val fontScale = context.resources.configuration.fontScale.coerceAtLeast(1f)
                        val layout = calculateLayout(LocalSize.current, fontScale)
                        TodayCoursesContent(context, snapshot, layout)
                    }
                }
            } finally {
                collectJob.cancel()
            }
        }
    }
}

class TodayCoursesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayCoursesWidget

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        val app = context.applicationContext as? CSUSTPlanetApplication ?: return
        app.ensureAlarmTasksInitialized()
        app.todayCoursesWidgetCoordinator.onWidgetsEnabledOrUpdated()
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        val app = context.applicationContext as? CSUSTPlanetApplication ?: return
        app.ensureAlarmTasksInitialized()
        app.todayCoursesWidgetCoordinator.onWidgetsEnabledOrUpdated()
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        val app = context.applicationContext as? CSUSTPlanetApplication ?: return
        app.ensureAlarmTasksInitialized()
        app.todayCoursesWidgetCoordinator.onAllWidgetsDisabled()
    }
}

@Composable
private fun TodayCoursesContent(
    context: Context,
    snapshot: TodayCoursesWidgetSnapshot?,
    layout: TodayWidgetLayout,
) {
    val colors = GlanceTheme.colors
    val openApp = actionStartActivity(
        Intent(context, MainActivity::class.java)
            .setAction(OPEN_COURSE_SCHEDULE_WIDGET)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
    )
    val panel = GlanceModifier
        .fillMaxSize()
        .background(colors.widgetBackground)
        .appWidgetBackground()
        .cornerRadius(24.dp)
        .clickable(openApp)
        .padding(horizontal = panelHorizontalPadding, vertical = panelVerticalPadding)

    if (snapshot == null) {
        Box(panel, contentAlignment = Alignment.Center) {
            CourseWidgetEmptyState(context)
        }
        return
    }

    Column(panel) {
        CourseWidgetHeader(context, snapshot, layout)
        Box(GlanceModifier.fillMaxWidth().padding(vertical = dividerPadding)) {
            Box(GlanceModifier.fillMaxWidth().height(dividerHeight).background(subtleDivider)) {}
        }
        val bodyModifier = GlanceModifier.fillMaxWidth().defaultWeight()
        when (val body = snapshot.body) {
            is TodayCoursesBody.BeforeSemester -> {
                Box(bodyModifier, contentAlignment = Alignment.Center) {
                    CourseWidgetBeforeSemester(context, snapshot.date, body.daysUntilStart)
                }
            }
            TodayCoursesBody.AfterSemester -> {
                Box(bodyModifier, contentAlignment = Alignment.Center) {
                    CourseWidgetAfterSemester(context)
                }
            }
            is TodayCoursesBody.Today -> {
                val metrics = layout.listMetrics()
                CourseWidgetList(
                    context = context,
                    courses = body.courses.take(metrics.capacity),
                    courseColors = snapshot.courseColors,
                    compact = layout.compact,
                    rowHeight = metrics.rowHeight,
                    modifier = bodyModifier,
                )
            }
            is TodayCoursesBody.TomorrowPreview -> {
                if (body.courses.isEmpty()) {
                    Box(bodyModifier, contentAlignment = Alignment.Center) {
                        TomorrowEmptyState(context, body.hadCoursesToday, layout.compact)
                    }
                } else {
                    TomorrowPreviewContent(
                        context = context,
                        courses = body.courses,
                        courseColors = snapshot.courseColors,
                        layout = layout,
                        modifier = bodyModifier,
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseWidgetHeader(
    context: Context,
    snapshot: TodayCoursesWidgetSnapshot,
    layout: TodayWidgetLayout,
) {
    val colors = GlanceTheme.colors
    val weekdayText = weekdayShortText(context, snapshot.date)
    val statusText = when (val status = snapshot.headerStatus) {
        TodayCoursesHeaderStatus.BeforeSemester -> context.getString(R.string.overview_semester_not_started)
        TodayCoursesHeaderStatus.AfterSemester -> context.getString(R.string.overview_semester_ended)
        is TodayCoursesHeaderStatus.InSemester -> context.getString(R.string.schedule_course_week, status.week)
    }
    val statusColor = when (snapshot.headerStatus) {
        is TodayCoursesHeaderStatus.InSemester -> colors.onSurface
        else -> colors.onSurfaceVariant
    }

    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (!layout.compact) {
            val titleText = context.getString(R.string.overview_my_schedule)
            val scheduleLabel = snapshot.scheduleName ?: context.getString(R.string.overview_default_semester)
            val estimatedScheduleWidth = estimateTextWidthDp(scheduleLabel, 13f * layout.fontScale)
            val fixedWidth = panelHorizontalPadding * 2 +
                estimateTextWidthDp(titleText, 14f * layout.fontScale) +
                estimateTextWidthDp(weekdayText, 14f * layout.fontScale) +
                estimateTextWidthDp(statusText, 14f * layout.fontScale) +
                16.dp
            val availableForSchedule = (layout.width - fixedWidth).coerceAtLeast(0.dp)
            val constrainScheduleName = estimatedScheduleWidth > availableForSchedule

            Row(
                modifier = GlanceModifier.defaultWeight().padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = titleText,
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
                    style = TextStyle(color = accentRed, fontSize = 14.sp),
                    maxLines = 1,
                )
            }
        } else {
            Text(
                text = weekdayText,
                style = TextStyle(color = accentRed, fontSize = 14.sp),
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
private fun TomorrowPreviewContent(
    context: Context,
    courses: List<TodayWidgetCourse>,
    courseColors: Map<String, Color>,
    layout: TodayWidgetLayout,
    modifier: GlanceModifier,
) {
    val colors = GlanceTheme.colors
    val summaryFontSize = when {
        layout.compact -> 9.sp
        layout.large -> 11.sp
        else -> 10.sp
    }
    val summaryEstimatedHeight = (if (layout.large) 18.dp else 16.dp) * layout.fontScale
    val summarySpacing = if (layout.large) 4.dp else 3.dp
    val titleGap = if (layout.compact) 2.dp else 4.dp
    val metrics = layout.listMetrics(reservedTopHeight = summaryEstimatedHeight + summarySpacing)

    Column(modifier) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = context.getString(R.string.overview_tomorrow_preview_title),
                modifier = GlanceModifier.padding(end = titleGap),
                style = TextStyle(color = accentRed, fontSize = summaryFontSize, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
            Text(
                text = context.getString(R.string.course_widget_tomorrow_count_prefix),
                style = TextStyle(color = colors.onSurface, fontSize = summaryFontSize, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
            Text(
                text = courses.size.toString(),
                style = TextStyle(color = colors.primary, fontSize = summaryFontSize, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
            Text(
                text = context.getString(R.string.overview_tomorrow_course_count_suffix),
                style = TextStyle(color = colors.onSurface, fontSize = summaryFontSize, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
        }
        Spacer(GlanceModifier.height(summarySpacing))
        CourseWidgetList(
            context = context,
            courses = courses.take(metrics.capacity),
            courseColors = courseColors,
            compact = layout.compact,
            rowHeight = metrics.rowHeight,
            modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
        )
    }
}

@Composable
private fun CourseWidgetList(
    context: Context,
    courses: List<TodayWidgetCourse>,
    courseColors: Map<String, Color>,
    compact: Boolean,
    rowHeight: Dp,
    modifier: GlanceModifier,
) {
    Column(modifier) {
        courses.forEachIndexed { index, course ->
            val topSpacing = if (index == 0) 0.dp else rowSpacing
            CourseRow(
                context = context,
                course = course,
                baseColor = courseColors[course.courseName] ?: fallbackCourseColor,
                compact = compact,
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(rowHeight + topSpacing)
                    .padding(top = topSpacing),
            )
        }
    }
}

@Composable
private fun CourseRow(
    context: Context,
    course: TodayWidgetCourse,
    baseColor: Color,
    compact: Boolean,
    modifier: GlanceModifier,
) {
    val colors = GlanceTheme.colors
    val classroom = course.classroom ?: context.getString(R.string.course_widget_no_classroom)
    val teacher = course.teacher ?: context.getString(R.string.course_widget_no_teacher)
    val barColor = ColorProvider(day = baseColor, night = baseColor)
    val cardColor = ColorProvider(
        day = baseColor.copy(alpha = 0.10f),
        night = baseColor.copy(alpha = 0.16f),
    )

    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            GlanceModifier
                .fillMaxHeight()
                .width(4.dp)
                .background(barColor)
                .cornerRadius(2.dp),
        ) {}
        Spacer(GlanceModifier.width(3.dp))
        if (compact) {
            Column(
                modifier = GlanceModifier
                    .fillMaxHeight()
                    .defaultWeight()
                    .background(cardColor)
                    .cornerRadius(6.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = course.courseName,
                    style = TextStyle(color = colors.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = classroom,
                        style = TextStyle(color = colors.onSurfaceVariant, fontSize = 10.sp),
                        maxLines = 1,
                    )
                    Spacer(GlanceModifier.width(4.dp))
                    Text(
                        text = teacher,
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(color = colors.onSurfaceVariant, fontSize = 10.sp),
                        maxLines = 1,
                    )
                }
                Text(
                    text = context.getString(R.string.course_widget_time_range, course.startTime, course.endTime),
                    style = TextStyle(color = colors.onSurface, fontSize = 10.sp),
                    maxLines = 1,
                )
            }
        } else {
            Row(
                modifier = GlanceModifier
                    .fillMaxHeight()
                    .defaultWeight()
                    .background(cardColor)
                    .cornerRadius(6.dp)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = GlanceModifier.defaultWeight().padding(end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = course.courseName,
                        style = TextStyle(color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = classroom,
                            style = TextStyle(color = colors.onSurfaceVariant, fontSize = 12.sp),
                            maxLines = 1,
                        )
                        Spacer(GlanceModifier.width(4.dp))
                        Text(
                            text = teacher,
                            modifier = GlanceModifier.defaultWeight(),
                            style = TextStyle(color = colors.onSurfaceVariant, fontSize = 12.sp),
                            maxLines = 1,
                        )
                    }
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = course.startTime,
                        style = TextStyle(color = colors.onSurface, fontSize = 13.sp),
                        maxLines = 1,
                    )
                    Text(
                        text = course.endTime,
                        style = TextStyle(color = colors.onSurface, fontSize = 13.sp),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseWidgetEmptyState(context: Context) {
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
private fun CourseWidgetBeforeSemester(context: Context, date: LocalDate, daysUntilStart: Int) {
    val colors = GlanceTheme.colors
    val subtitle = if (daysUntilStart > TodayCoursesWidgetPlan.SEMESTER_START_THRESHOLD_DAYS) {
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
private fun CourseWidgetAfterSemester(context: Context) {
    Text(
        text = context.getString(R.string.overview_semester_ended),
        style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold),
        maxLines = 1,
    )
}

@Composable
private fun TomorrowEmptyState(context: Context, hadCoursesToday: Boolean, compact: Boolean) {
    val colors = GlanceTheme.colors
    val reason = context.getString(
        if (hadCoursesToday) R.string.overview_courses_finished else R.string.overview_no_courses_today,
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = reason,
            style = TextStyle(
                color = colors.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            ),
            maxLines = if (compact) 2 else 1,
        )
        Spacer(GlanceModifier.height(4.dp))
        Text(
            text = context.getString(R.string.overview_no_courses_tomorrow),
            style = TextStyle(color = colors.onSurfaceVariant, fontSize = 12.sp, textAlign = TextAlign.Center),
            maxLines = 1,
        )
    }
}

private fun weekdayShortText(context: Context, date: LocalDate): String {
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

private fun estimateTextWidthDp(text: String, fontSizeSp: Float): Dp {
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
