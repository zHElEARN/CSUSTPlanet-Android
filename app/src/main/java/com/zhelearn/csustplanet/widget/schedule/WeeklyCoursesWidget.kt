package com.zhelearn.csustplanet.widget.schedule

import android.appwidget.AppWidgetManager
import android.content.Context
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
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.zhelearn.csustkit.SectionTime
import com.zhelearn.csustplanet.CSUSTPlanetApplication
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.schedule.ActiveCourseSchedule
import java.time.LocalDate
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val TAG = "WeeklyCoursesWidget"

private val weeklyBaseWidth = 244.dp
private val weeklyResponsiveHeights = listOf(260.dp, 330.dp, 390.dp, 440.dp, 510.dp, 600.dp)
private val weeklyResponsiveSizes = weeklyResponsiveHeights.map { DpSize(weeklyBaseWidth, it) }.toSet()

private val timeColumnWidth = 28.dp
private val gridColumnSpacing = 2.dp
private val gridRowSpacing = 2.dp
private val dateHeaderGap = 4.dp

private val emptyCellBackground = ColorProvider(Color(0x0B000000), Color(0x0FFFFFFF))
private val courseCardTextPrimary = ColorProvider(Color.White, Color.White)
private val courseCardTextSecondary = ColorProvider(Color(0xF2FFFFFF), Color(0xF2FFFFFF))

private data class WeeklyGridLayout(
    val width: Dp,
    val fontScale: Float,
    val visibleSections: Int,
    val sectionHeight: Dp,
)

private fun calculateWeeklyLayout(size: DpSize, fontScale: Float): WeeklyGridLayout {
    val visibleSections = when {
        size.height >= 500.dp -> 10
        size.height >= 390.dp -> 8
        else -> 6
    }
    val headerHeight = 20.dp * fontScale
    val dateHeaderHeight = 32.dp * fontScale
    val gridAvailableHeight = (size.height - widgetPanelVerticalPadding * 2 - headerHeight -
        widgetDividerPadding * 2 - widgetDividerHeight - dateHeaderHeight - dateHeaderGap)
        .coerceAtLeast(0.dp)
    val sectionHeight = ((gridAvailableHeight - gridRowSpacing * (visibleSections - 1)) / visibleSections)
        .coerceAtLeast(0.dp)
    return WeeklyGridLayout(
        width = size.width,
        fontScale = fontScale,
        visibleSections = visibleSections,
        sectionHeight = sectionHeight,
    )
}

internal object WeeklyCoursesWidget : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*>? = null
    override val sizeMode = SizeMode.Responsive(weeklyResponsiveSizes)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as CSUSTPlanetApplication
        app.ensureAlarmTasksInitialized()
        val schedules = app.courseScheduleRepository.activeCourseSchedule.catch { error ->
            Log.w(TAG, "Could not read active course schedule", error)
            emit(ActiveCourseSchedule(customId = null, name = null, data = null))
        }
        val triggers = app.weeklyCoursesWidgetCoordinator.renderTrigger
        val initialSchedule = schedules.first()
        val initialTrigger = triggers.value
        val initialSnapshot = WeeklyCoursesWidgetPlan.resolveSnapshot(initialSchedule, initialTrigger.resolveNow())
        val snapshotState = MutableStateFlow(initialSnapshot)

        coroutineScope {
            val collectJob = launch {
                combine(schedules, triggers) { active, trigger -> active to trigger }
                    .distinctUntilChanged()
                    .collect { (active, trigger) ->
                        if (active == initialSchedule && trigger == initialTrigger) return@collect
                        snapshotState.value = WeeklyCoursesWidgetPlan.resolveSnapshot(active, trigger.resolveNow())
                    }
            }
            try {
                provideContent {
                    val snapshot by snapshotState.collectAsState()
                    GlanceTheme {
                        val fontScale = context.resources.configuration.fontScale.coerceAtLeast(1f)
                        val layout = calculateWeeklyLayout(LocalSize.current, fontScale)
                        WeeklyCoursesContent(context, snapshot, layout)
                    }
                }
            } finally {
                collectJob.cancel()
            }
        }
    }
}

class WeeklyCoursesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeeklyCoursesWidget

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        val app = context.applicationContext as? CSUSTPlanetApplication ?: return
        app.ensureAlarmTasksInitialized()
        app.weeklyCoursesWidgetCoordinator.onWidgetsEnabledOrUpdated()
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        val app = context.applicationContext as? CSUSTPlanetApplication ?: return
        app.ensureAlarmTasksInitialized()
        app.weeklyCoursesWidgetCoordinator.onWidgetsEnabledOrUpdated()
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        val app = context.applicationContext as? CSUSTPlanetApplication ?: return
        app.ensureAlarmTasksInitialized()
        app.weeklyCoursesWidgetCoordinator.onAllWidgetsDisabled()
    }
}

@Composable
private fun WeeklyCoursesContent(
    context: Context,
    snapshot: WeeklyCoursesWidgetSnapshot?,
    layout: WeeklyGridLayout,
) {
    val colors = GlanceTheme.colors
    val openApp = openCourseScheduleAction(context)
    val panel = GlanceModifier
        .fillMaxSize()
        .background(colors.widgetBackground)
        .appWidgetBackground()
        .cornerRadius(24.dp)
        .clickable(openApp)
        .padding(horizontal = widgetPanelHorizontalPadding, vertical = widgetPanelVerticalPadding)

    if (snapshot == null) {
        Box(panel, contentAlignment = Alignment.Center) {
            CourseWidgetEmptyState(context)
        }
        return
    }

    Column(panel) {
        CourseWidgetHeader(
            context = context,
            title = context.getString(R.string.weekly_course_widget_title),
            date = snapshot.date,
            scheduleName = snapshot.scheduleName,
            headerStatus = snapshot.headerStatus,
            compact = false,
            width = layout.width,
            fontScale = layout.fontScale,
        )
        CourseWidgetDivider()
        val bodyModifier = GlanceModifier.fillMaxWidth().defaultWeight()
        when (val body = snapshot.body) {
            is WeeklyCoursesBody.BeforeSemester -> {
                Box(bodyModifier, contentAlignment = Alignment.Center) {
                    CourseWidgetBeforeSemester(context, snapshot.date, body.daysUntilStart)
                }
            }
            WeeklyCoursesBody.AfterSemester -> {
                Box(bodyModifier, contentAlignment = Alignment.Center) {
                    CourseWidgetAfterSemester(context)
                }
            }
            is WeeklyCoursesBody.InSemester -> {
                WeeklyGridBody(
                    context = context,
                    today = snapshot.date,
                    snapshot = snapshot,
                    body = body,
                    layout = layout,
                    modifier = bodyModifier,
                )
            }
        }
    }
}

@Composable
private fun WeeklyGridBody(
    context: Context,
    today: LocalDate,
    snapshot: WeeklyCoursesWidgetSnapshot,
    body: WeeklyCoursesBody.InSemester,
    layout: WeeklyGridLayout,
    modifier: GlanceModifier,
) {
    val totalSections = body.sectionTimes.size.coerceAtLeast(1)
    val visibleCount = layout.visibleSections.coerceAtMost(totalSections)
    val firstSection = WeeklyCoursesWidgetPlan.firstVisibleSection(
        nowTime = snapshot.time,
        visibleCount = visibleCount,
        totalSections = totalSections,
    )

    Column(modifier) {
        WeeklyDateHeaderRow(
            context = context,
            dates = body.dates,
            today = today,
            fontScale = layout.fontScale,
        )
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(top = dateHeaderGap),
            verticalAlignment = Alignment.Top,
        ) {
            WeeklyTimeColumn(
                firstSection = firstSection,
                visibleCount = visibleCount,
                sectionTimes = body.sectionTimes,
                sectionHeight = layout.sectionHeight,
                fontScale = layout.fontScale,
            )
            for (dayIndex in 0 until 7) {
                val segments = WeeklyCoursesWidgetPlan.buildDaySegments(
                    dayCourses = body.coursesByDay.getOrElse(dayIndex) { emptyList() },
                    firstSection = firstSection,
                    visibleCount = visibleCount,
                )
                WeeklyDayColumn(
                    context = context,
                    visibleCount = visibleCount,
                    segments = segments,
                    courseColors = snapshot.courseColors,
                    sectionHeight = layout.sectionHeight,
                    fontScale = layout.fontScale,
                    modifier = GlanceModifier.defaultWeight().padding(start = gridColumnSpacing),
                )
            }
        }
    }
}

@Composable
private fun WeeklyDateHeaderRow(
    context: Context,
    dates: List<LocalDate>,
    today: LocalDate,
    fontScale: Float,
) {
    val colors = GlanceTheme.colors
    val weekdaysShort = context.resources.getStringArray(R.array.weekly_course_widget_weekdays_short)
    val monthNumber = dates.firstOrNull()?.monthValue?.toString().orEmpty()
    val badgeSize = 18.dp * fontScale

    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(
            modifier = GlanceModifier.width(timeColumnWidth),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (monthNumber.isNotEmpty()) {
                Text(
                    text = monthNumber,
                    style = TextStyle(color = colors.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
                Text(
                    text = context.getString(R.string.weekly_course_widget_month_suffix),
                    style = TextStyle(color = colors.onSurfaceVariant, fontSize = 8.sp),
                    maxLines = 1,
                )
            }
        }
        for (dayIndex in 0 until 7) {
            val date = dates.getOrNull(dayIndex)
            val isToday = date == today
            val label = weekdaysShort.getOrElse(dayIndex) { "" }
            Column(
                modifier = GlanceModifier.defaultWeight().padding(start = gridColumnSpacing),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = TextStyle(
                        color = if (isToday) colors.primary else colors.onSurfaceVariant,
                        fontSize = 10.sp,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
                val badgeModifier = if (isToday) {
                    GlanceModifier.size(badgeSize).background(colors.primary).cornerRadius(badgeSize / 2)
                } else {
                    GlanceModifier.size(badgeSize)
                }
                Box(badgeModifier, contentAlignment = Alignment.Center) {
                    Text(
                        text = date?.dayOfMonth?.toString().orEmpty(),
                        style = TextStyle(
                            color = if (isToday) colors.onPrimary else colors.onSurface,
                            fontSize = 11.sp,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklyTimeColumn(
    firstSection: Int,
    visibleCount: Int,
    sectionTimes: List<SectionTime>,
    sectionHeight: Dp,
    fontScale: Float,
) {
    val colors = GlanceTheme.colors
    val showEndTime = sectionHeight >= 34.dp * fontScale
    val showStartTime = sectionHeight >= 24.dp * fontScale

    Column(GlanceModifier.width(timeColumnWidth)) {
        for (offset in 0 until visibleCount) {
            val section = firstSection + offset
            val topPad = if (offset == 0) 0.dp else gridRowSpacing
            val time = sectionTimes.getOrNull(section - 1)
            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(sectionHeight + topPad)
                    .padding(top = topPad),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = section.toString(),
                    style = TextStyle(color = colors.onSurface, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
                if (time != null && showStartTime) {
                    Text(
                        text = time.start,
                        style = TextStyle(color = colors.onSurfaceVariant, fontSize = 7.sp),
                        maxLines = 1,
                    )
                    if (showEndTime) {
                        Text(
                            text = time.end,
                            style = TextStyle(color = colors.onSurfaceVariant, fontSize = 7.sp),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyDayColumn(
    context: Context,
    visibleCount: Int,
    segments: List<WeeklyColumnSegment>,
    courseColors: Map<String, Color>,
    sectionHeight: Dp,
    fontScale: Float,
    modifier: GlanceModifier,
) {
    Box(modifier, contentAlignment = Alignment.TopStart) {
        Column(GlanceModifier.fillMaxWidth()) {
            for (index in 0 until visibleCount) {
                val topPad = if (index == 0) 0.dp else gridRowSpacing
                Box(
                    GlanceModifier
                        .fillMaxWidth()
                        .height(sectionHeight + topPad)
                        .padding(top = topPad),
                ) {
                    Box(
                        GlanceModifier
                            .fillMaxSize()
                            .background(emptyCellBackground)
                            .cornerRadius(4.dp),
                    ) {}
                }
            }
        }
        Column(GlanceModifier.fillMaxWidth()) {
            segments.forEachIndexed { index, segment ->
                val topPad = if (index == 0) 0.dp else gridRowSpacing
                val blockHeight = sectionHeight * segment.span + gridRowSpacing * (segment.span - 1)
                when (segment) {
                    is WeeklyColumnSegment.Empty -> {
                        Spacer(GlanceModifier.fillMaxWidth().height(blockHeight + topPad))
                    }
                    is WeeklyColumnSegment.Course -> {
                        val baseColor = courseColors[segment.courseName] ?: widgetFallbackCourseColor
                        WeeklyCourseCell(
                            context = context,
                            courseName = segment.courseName,
                            classroom = segment.classroom,
                            baseColor = baseColor,
                            blockHeight = blockHeight,
                            sectionHeight = sectionHeight,
                            fontScale = fontScale,
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .height(blockHeight + topPad)
                                .padding(top = topPad),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyCourseCell(
    context: Context,
    courseName: String,
    classroom: String?,
    baseColor: Color,
    blockHeight: Dp,
    sectionHeight: Dp,
    fontScale: Float,
    modifier: GlanceModifier,
) {
    val compactText = sectionHeight < 38.dp * fontScale
    val nameFontSize = if (compactText) 9.sp else 10.sp
    val roomFontSize = if (compactText) 7.sp else 8.sp
    val roomMaxLines = if (blockHeight >= 56.dp * fontScale) 2 else 1
    val roomLineHeight = (if (compactText) 10.5.dp else 12.dp) * fontScale
    val roomReserve = roomLineHeight * roomMaxLines + 1.dp
    val nameLineHeight = (if (compactText) 13.dp else 14.5.dp) * fontScale
    val nameMaxLines = ((blockHeight - 4.dp - roomReserve) / nameLineHeight).toInt().coerceIn(1, 6)
    val roomLabel = context.getString(
        R.string.weekly_course_widget_classroom,
        classroom ?: context.getString(R.string.course_widget_no_classroom),
    )

    Box(modifier) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(day = baseColor, night = baseColor))
                .cornerRadius(4.dp)
                .padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = courseName,
                style = TextStyle(
                    color = courseCardTextPrimary,
                    fontSize = nameFontSize,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = nameMaxLines,
            )
            if (blockHeight >= 24.dp * fontScale) {
                Text(
                    text = roomLabel,
                    modifier = GlanceModifier.padding(top = 1.dp),
                    style = TextStyle(
                        color = courseCardTextSecondary,
                        fontSize = roomFontSize,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = roomMaxLines,
                )
            }
        }
    }
}
