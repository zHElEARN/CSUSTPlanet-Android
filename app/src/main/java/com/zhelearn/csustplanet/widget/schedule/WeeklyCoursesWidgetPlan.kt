package com.zhelearn.csustplanet.widget.schedule

import androidx.compose.ui.graphics.Color
import com.zhelearn.csustkit.SectionTime
import com.zhelearn.csustkit.SemesterStatus
import com.zhelearn.csustkit.datesOfWeek
import com.zhelearn.csustkit.semesterStatus
import com.zhelearn.csustkit.weeklyCourses
import com.zhelearn.csustplanet.data.schedule.ActiveCourseSchedule
import com.zhelearn.csustplanet.data.schedule.occurrence
import com.zhelearn.csustplanet.data.schedule.schoolSectionTimes
import com.zhelearn.csustplanet.data.schedule.schoolZone
import com.zhelearn.csustplanet.data.schedule.toCalendarDate
import com.zhelearn.csustplanet.data.schedule.toLocalDate
import com.zhelearn.csustplanet.data.schedule.toRustCourses
import com.zhelearn.csustplanet.ui.features.schedule.courseColors
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

internal data class WeeklyCourseBlock(
    val courseName: String,
    val classroom: String?,
    val startSection: Int,
    val endSection: Int,
    val dayColumnIndex: Int,
)

internal sealed interface WeeklyColumnSegment {
    val span: Int

    data class Empty(override val span: Int) : WeeklyColumnSegment
    data class Course(
        val courseName: String,
        val classroom: String?,
        override val span: Int,
    ) : WeeklyColumnSegment
}

internal sealed interface WeeklyCoursesBody {
    data class BeforeSemester(val daysUntilStart: Int) : WeeklyCoursesBody
    data object AfterSemester : WeeklyCoursesBody
    data class InSemester(
        val week: Int,
        val dates: List<LocalDate>,
        val sectionTimes: List<SectionTime>,
        val coursesByDay: List<List<WeeklyCourseBlock>>,
    ) : WeeklyCoursesBody
}

internal data class WeeklyCoursesWidgetSnapshot(
    val date: LocalDate,
    val time: LocalTime,
    val scheduleName: String?,
    val headerStatus: CourseWidgetHeaderStatus,
    val body: WeeklyCoursesBody,
    val courseColors: Map<String, Color>,
)

internal object WeeklyCoursesWidgetPlan {
    private val WINDOW_SHIFT_MORNING: LocalTime = LocalTime.of(9, 40)
    private val WINDOW_SHIFT_NOON: LocalTime = LocalTime.of(11, 50)

    fun resolveSnapshot(
        active: ActiveCourseSchedule,
        now: Instant,
    ): WeeklyCoursesWidgetSnapshot? {
        val schedule = active.data ?: return null
        val startDate = runCatching { LocalDate.parse(schedule.startDate) }.getOrNull() ?: return null
        val zonedNow = now.atZone(schoolZone)
        val today = zonedNow.toLocalDate()
        val nowTime = zonedNow.toLocalTime()
        val start = startDate.toCalendarDate()
        val weekCount = schedule.resolvedWeekCount.toLong()
        val status = semesterStatus(start, today.toCalendarDate(), weekCount)
        val colors = courseColors(schedule.courses)
        val scheduleName = active.name?.takeIf { it.isNotBlank() }
            ?: schedule.semester?.takeIf { it.isNotBlank() }

        val (headerStatus, body) = when (status) {
            is SemesterStatus.BeforeSemester -> {
                CourseWidgetHeaderStatus.BeforeSemester to
                    WeeklyCoursesBody.BeforeSemester(status.daysUntilStart.toInt())
            }
            is SemesterStatus.AfterSemester -> {
                CourseWidgetHeaderStatus.AfterSemester to WeeklyCoursesBody.AfterSemester
            }
            is SemesterStatus.InSemester -> {
                val week = status.week.toInt()
                val times = schoolSectionTimes()
                val dates = datesOfWeek(status.week, start).map { it.toLocalDate() }
                val rustCourses = schedule.toRustCourses()
                val weekOccurrences = weeklyCourses(rustCourses)[status.week].orEmpty()
                val grouped = List(7) { mutableListOf<WeeklyCourseBlock>() }
                weekOccurrences.forEach { raw ->
                    val occ = schedule.occurrence(raw)
                    val session = occ.session
                    if (session.start < 1 || session.end < session.start || session.end > times.size) {
                        return@forEach
                    }
                    val dayCol = session.day % 7
                    if (dayCol !in 0..6) return@forEach
                    grouped[dayCol].add(
                        WeeklyCourseBlock(
                            courseName = occ.course.name,
                            classroom = session.classroom?.takeIf { it.isNotBlank() },
                            startSection = session.start,
                            endSection = session.end,
                            dayColumnIndex = dayCol,
                        ),
                    )
                }
                CourseWidgetHeaderStatus.InSemester(week) to WeeklyCoursesBody.InSemester(
                    week = week,
                    dates = dates,
                    sectionTimes = times,
                    coursesByDay = grouped,
                )
            }
        }

        return WeeklyCoursesWidgetSnapshot(
            date = today,
            time = nowTime,
            scheduleName = scheduleName,
            headerStatus = headerStatus,
            body = body,
            courseColors = colors,
        )
    }

    fun firstVisibleSection(
        nowTime: LocalTime,
        visibleCount: Int,
        totalSections: Int,
    ): Int {
        val clampedCount = visibleCount.coerceIn(1, totalSections.coerceAtLeast(1))
        val maxStart = (totalSections - clampedCount + 1).coerceAtLeast(1)
        return when {
            clampedCount >= totalSections -> 1
            clampedCount >= 8 -> {
                if (nowTime.isBefore(WINDOW_SHIFT_MORNING)) 1 else minOf(3, maxStart)
            }
            else -> when {
                nowTime.isBefore(WINDOW_SHIFT_MORNING) -> 1
                nowTime.isBefore(WINDOW_SHIFT_NOON) -> minOf(3, maxStart)
                else -> minOf(5, maxStart)
            }
        }
    }

    fun buildDaySegments(
        dayCourses: List<WeeklyCourseBlock>,
        firstSection: Int,
        visibleCount: Int,
    ): List<WeeklyColumnSegment> {
        if (visibleCount <= 0) return emptyList()
        val lastSection = firstSection + visibleCount - 1
        val candidates = dayCourses
            .filter { it.endSection >= firstSection && it.startSection <= lastSection }
            .sortedWith(
                compareBy<WeeklyCourseBlock> { it.startSection }
                    .thenBy { it.endSection }
                    .thenBy { it.courseName }
                    .thenBy { it.classroom.orEmpty() },
            )

        val occupied = BooleanArray(visibleCount)
        val placed = mutableListOf<PlacedBlock>()
        for (block in candidates) {
            val startIdx = (maxOf(block.startSection, firstSection) - firstSection).coerceIn(0, visibleCount - 1)
            val endIdx = (minOf(block.endSection, lastSection) - firstSection).coerceIn(startIdx, visibleCount - 1)
            if ((startIdx..endIdx).any { occupied[it] }) continue
            for (idx in startIdx..endIdx) occupied[idx] = true
            placed += PlacedBlock(
                startIdx = startIdx,
                endIdx = endIdx,
                courseName = block.courseName,
                classroom = block.classroom,
            )
        }
        placed.sortBy { it.startIdx }

        val segments = mutableListOf<WeeklyColumnSegment>()
        var cursor = 0
        for (item in placed) {
            if (item.startIdx > cursor) {
                segments += WeeklyColumnSegment.Empty(item.startIdx - cursor)
            }
            segments += WeeklyColumnSegment.Course(
                courseName = item.courseName,
                classroom = item.classroom,
                span = item.endIdx - item.startIdx + 1,
            )
            cursor = item.endIdx + 1
        }
        if (cursor < visibleCount) {
            segments += WeeklyColumnSegment.Empty(visibleCount - cursor)
        }
        return segments
    }

    /**
     * 计算表格小组件下一次刷新时机：
     * - 无课表数据：无需调度
     * - 学期未开始 / 已结束：次日 00:00（Asia/Shanghai）
     * - 学期中：当天 09:40、11:50（滑动节次窗口切换点）与次日 00:00 中的最早时间
     */
    fun nextTriggerTime(
        active: ActiveCourseSchedule,
        now: Instant,
    ): Instant? {
        val schedule = active.data ?: return null
        val startDate = runCatching { LocalDate.parse(schedule.startDate) }.getOrNull() ?: return null
        val today = now.atZone(schoolZone).toLocalDate()
        val nextMidnight = today.plusDays(1).atStartOfDay(schoolZone).toInstant()
        val start = startDate.toCalendarDate()
        val weekCount = schedule.resolvedWeekCount.toLong()
        val status = semesterStatus(start, today.toCalendarDate(), weekCount)
        if (status !is SemesterStatus.InSemester) {
            return nextMidnight.takeIf { it.isAfter(now) }
        }

        val morningShift = today.atTime(WINDOW_SHIFT_MORNING).atZone(schoolZone).toInstant()
        val noonShift = today.atTime(WINDOW_SHIFT_NOON).atZone(schoolZone).toInstant()
        return listOf(morningShift, noonShift, nextMidnight)
            .filter { it.isAfter(now) }
            .minOrNull()
    }

    private data class PlacedBlock(
        val startIdx: Int,
        val endIdx: Int,
        val courseName: String,
        val classroom: String?,
    )
}
