package com.zhelearn.csustplanet.widget.schedule

import androidx.compose.ui.graphics.Color
import com.zhelearn.csustkit.SectionTime
import com.zhelearn.csustkit.SemesterStatus
import com.zhelearn.csustkit.coursesOn
import com.zhelearn.csustkit.semesterStatus
import com.zhelearn.csustkit.timeRange
import com.zhelearn.csustkit.unfinishedCourses
import com.zhelearn.csustplanet.data.schedule.ActiveCourseSchedule
import com.zhelearn.csustplanet.data.schedule.ScheduledOccurrence
import com.zhelearn.csustplanet.data.schedule.occurrence
import com.zhelearn.csustplanet.data.schedule.schoolSectionTimes
import com.zhelearn.csustplanet.data.schedule.schoolZone
import com.zhelearn.csustplanet.data.schedule.toCalendarDate
import com.zhelearn.csustplanet.data.schedule.toRustCourses
import com.zhelearn.csustplanet.ui.features.schedule.courseColors
import java.time.Instant
import java.time.LocalDate

internal data class TodayWidgetCourse(
    val courseName: String,
    val teacher: String?,
    val classroom: String?,
    val startTime: String,
    val endTime: String,
)

internal sealed interface TodayCoursesHeaderStatus {
    data object BeforeSemester : TodayCoursesHeaderStatus
    data class InSemester(val week: Int) : TodayCoursesHeaderStatus
    data object AfterSemester : TodayCoursesHeaderStatus
}

internal sealed interface TodayCoursesBody {
    data class BeforeSemester(val daysUntilStart: Int) : TodayCoursesBody
    data object AfterSemester : TodayCoursesBody
    data class Today(val courses: List<TodayWidgetCourse>) : TodayCoursesBody
    data class TomorrowPreview(val hadCoursesToday: Boolean, val courses: List<TodayWidgetCourse>) : TodayCoursesBody
}

internal data class TodayCoursesWidgetSnapshot(
    val date: LocalDate,
    val scheduleName: String?,
    val headerStatus: TodayCoursesHeaderStatus,
    val body: TodayCoursesBody,
    val courseColors: Map<String, Color>,
)

internal object TodayCoursesWidgetPlan {
    const val SEMESTER_START_THRESHOLD_DAYS = 7

    fun resolveSnapshot(
        active: ActiveCourseSchedule,
        now: Instant,
    ): TodayCoursesWidgetSnapshot? {
        val schedule = active.data ?: return null
        val startDate = runCatching { LocalDate.parse(schedule.startDate) }.getOrNull() ?: return null
        val today = now.atZone(schoolZone).toLocalDate()
        val start = startDate.toCalendarDate()
        val weekCount = schedule.resolvedWeekCount.toLong()
        val status = semesterStatus(start, today.toCalendarDate(), weekCount)
        val colors = courseColors(schedule.courses)
        val scheduleName = active.name?.takeIf { it.isNotBlank() }
            ?: schedule.semester?.takeIf { it.isNotBlank() }

        val (headerStatus, body) = when (status) {
            is SemesterStatus.BeforeSemester -> {
                TodayCoursesHeaderStatus.BeforeSemester to
                    TodayCoursesBody.BeforeSemester(status.daysUntilStart.toInt())
            }
            is SemesterStatus.AfterSemester -> {
                TodayCoursesHeaderStatus.AfterSemester to TodayCoursesBody.AfterSemester
            }
            is SemesterStatus.InSemester -> {
                val rustCourses = schedule.toRustCourses()
                val times = schoolSectionTimes()
                val unfinished = unfinishedCourses(now, start, rustCourses, weekCount)
                    .mapNotNull { schedule.occurrence(it.occurrence).toWidgetCourse(times) }
                val resolvedBody = if (unfinished.isNotEmpty()) {
                    TodayCoursesBody.Today(unfinished)
                } else {
                    val todayCourses = coursesOn(today.toCalendarDate(), start, rustCourses, weekCount)
                    val tomorrowCourses = coursesOn(today.plusDays(1).toCalendarDate(), start, rustCourses, weekCount)
                        .mapNotNull { schedule.occurrence(it).toWidgetCourse(times) }
                    TodayCoursesBody.TomorrowPreview(
                        hadCoursesToday = todayCourses.isNotEmpty(),
                        courses = tomorrowCourses,
                    )
                }
                TodayCoursesHeaderStatus.InSemester(status.week.toInt()) to resolvedBody
            }
        }

        return TodayCoursesWidgetSnapshot(
            date = today,
            scheduleName = scheduleName,
            headerStatus = headerStatus,
            body = body,
            courseColors = colors,
        )
    }

    /**
     * 计算下一次需要刷新小组件的时间点：
     * - 无课表数据：无需定时刷新
     * - 学期未开始 / 已结束：次日 00:00（Asia/Shanghai），用于更新星期、倒计时/假期文案及状态切换
     * - 学期中：当天未结束课程的下课时间点（不显示上课中状态，无需上课点刷新）与次日 00:00 中的最早值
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

        val rustCourses = schedule.toRustCourses()
        val candidates = buildList {
            if (nextMidnight.isAfter(now)) {
                add(nextMidnight)
            }
            coursesOn(today.toCalendarDate(), start, rustCourses, weekCount).forEach { occurrence ->
                val rustSession = rustCourses.getOrNull(occurrence.courseIndex.toInt())
                    ?.sessions
                    ?.getOrNull(occurrence.sessionIndex.toInt())
                    ?: return@forEach
                val range = timeRange(rustSession, status.week, start) ?: return@forEach
                if (range.end.isAfter(now)) {
                    add(range.end)
                }
            }
        }
        return candidates.minOrNull()
    }

    private fun ScheduledOccurrence.toWidgetCourse(times: List<SectionTime>): TodayWidgetCourse? {
        if (session.start < 1 || session.end < session.start || session.end > times.size) return null
        return TodayWidgetCourse(
            courseName = course.name,
            teacher = course.teacher?.takeIf { it.isNotBlank() },
            classroom = session.classroom?.takeIf { it.isNotBlank() },
            startTime = times[session.start - 1].start,
            endTime = times[session.end - 1].end,
        )
    }
}
