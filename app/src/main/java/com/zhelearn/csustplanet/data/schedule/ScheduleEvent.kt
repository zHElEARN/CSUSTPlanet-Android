package com.zhelearn.csustplanet.data.schedule

import androidx.annotation.StringRes
import java.time.Instant

internal enum class ScheduleEventKind {
    Course, PhysicsExperiment, Exam, Assignment, ChaoxingAssignment, Electricity, Custom,
}

internal sealed interface ScheduleText {
    data class Literal(val value: String) : ScheduleText
    data class Resource(@param:StringRes val id: Int, val arguments: List<Any> = emptyList()) : ScheduleText
    data class Date(val value: Instant) : ScheduleText
    data class DateTime(val value: Instant) : ScheduleText
    data class WeekdayDateTime(val value: Instant) : ScheduleText
}

internal data class ScheduleEventDetail(@param:StringRes val labelRes: Int, val value: ScheduleText)

internal data class ScheduleEvent(
    val id: String,
    val kind: ScheduleEventKind,
    val start: Instant,
    val end: Instant? = null,
    val title: ScheduleText,
    val subtitle: String? = null,
    val location: String? = null,
    val details: List<ScheduleEventDetail> = emptyList(),
) {
    fun isEnded(at: Instant): Boolean = at >= (end ?: start)
}
