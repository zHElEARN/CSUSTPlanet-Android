package com.zhelearn.csustplanet.data.notification

import com.zhelearn.csustkit.timeRange
import com.zhelearn.csustplanet.data.schedule.ActiveCourseSchedule
import com.zhelearn.csustplanet.data.schedule.toCalendarDate
import com.zhelearn.csustplanet.data.schedule.toRustCourses
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

internal enum class CourseLiveUpdatePhase {
    Upcoming,
    InProgress,
    Ended,
}

internal data class CourseLiveUpdateOccurrence(
    val courseName: String,
    val teacher: String?,
    val classroom: String?,
    val start: Instant,
    val end: Instant,
) {
    val sessionKey: String
        get() = "${start.toEpochMilli()}|${end.toEpochMilli()}|$courseName|${classroom.orEmpty()}|${teacher.orEmpty()}"
}

internal data class CourseLiveUpdateState(
    val occurrence: CourseLiveUpdateOccurrence,
    val phase: CourseLiveUpdatePhase,
)

internal object CourseLiveUpdatePlan {
    val UPCOMING_THRESHOLD: Duration = Duration.ofMinutes(20)
    val RECENTLY_FINISHED_THRESHOLD: Duration = Duration.ofMinutes(5)

    fun collectOccurrences(active: ActiveCourseSchedule): List<CourseLiveUpdateOccurrence> {
        val schedule = active.data ?: return emptyList()
        val semesterStart = runCatching { LocalDate.parse(schedule.startDate).toCalendarDate() }.getOrNull()
            ?: return emptyList()
        val rustCourses = schedule.toRustCourses()
        val weekCount = schedule.resolvedWeekCount

        return buildList {
            schedule.courses.forEachIndexed { courseIndex, course ->
                course.sessions.forEachIndexed { sessionIndex, session ->
                    session.weeks.toSet().filter { it in 1..weekCount }.sorted().forEach { week ->
                        val range = timeRange(
                            rustCourses[courseIndex].sessions[sessionIndex],
                            week.toLong(),
                            semesterStart,
                        ) ?: return@forEach
                        if (!range.end.isAfter(range.start)) return@forEach
                        add(
                            CourseLiveUpdateOccurrence(
                                courseName = course.name,
                                teacher = course.teacher,
                                classroom = session.classroom,
                                start = range.start,
                                end = range.end,
                            ),
                        )
                    }
                }
            }
        }.sortedWith(
            compareBy<CourseLiveUpdateOccurrence> { it.start }
                .thenBy { it.end }
                .thenBy { it.courseName }
                .thenBy { it.classroom.orEmpty() }
                .thenBy { it.teacher.orEmpty() },
        ).distinct()
    }

    /**
     * 依次选取正在上的课、20 分钟内即将开始的课、5 分钟内刚下课的课。
     * 使用左闭右开区间，确保整点/边界闹钟触发时状态立即推进且不残留。
     */
    fun resolveState(
        occurrences: List<CourseLiveUpdateOccurrence>,
        now: Instant,
    ): CourseLiveUpdateState? {
        occurrences.firstOrNull { !now.isBefore(it.start) && now.isBefore(it.end) }?.let { current ->
            return CourseLiveUpdateState(current, CourseLiveUpdatePhase.InProgress)
        }

        occurrences
            .filter { now.isBefore(it.start) && !it.start.minus(UPCOMING_THRESHOLD).isAfter(now) }
            .minByOrNull { it.start }
            ?.let { upcoming ->
                return CourseLiveUpdateState(upcoming, CourseLiveUpdatePhase.Upcoming)
            }

        occurrences
            .filter { !now.isBefore(it.end) && now.isBefore(it.end.plus(RECENTLY_FINISHED_THRESHOLD)) }
            .maxByOrNull { it.end }
            ?.let { finished ->
                return CourseLiveUpdateState(finished, CourseLiveUpdatePhase.Ended)
            }

        return null
    }

    fun nextTriggerTime(
        occurrences: List<CourseLiveUpdateOccurrence>,
        now: Instant,
    ): Instant? {
        val activeOrFuture = occurrences.filter { it.end.plus(RECENTLY_FINISHED_THRESHOLD).isAfter(now) }
        if (activeOrFuture.isEmpty()) return null

        val currentState = resolveState(activeOrFuture, now)
        val candidates = buildSet {
            activeOrFuture.forEach { occ ->
                val boundaries = listOf(
                    occ.start.minus(UPCOMING_THRESHOLD),
                    occ.start,
                    occ.end,
                    occ.end.plus(RECENTLY_FINISHED_THRESHOLD),
                )
                boundaries.forEach { boundary ->
                    if (boundary.isAfter(now)) add(boundary)
                }
            }
        }.sorted()

        return candidates.firstOrNull { candidate ->
            resolveState(activeOrFuture, candidate) != currentState
        }
    }
}
