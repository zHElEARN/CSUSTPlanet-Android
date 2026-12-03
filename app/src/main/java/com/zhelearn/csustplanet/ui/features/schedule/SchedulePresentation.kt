package com.zhelearn.csustplanet.ui.features.schedule

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.schedule.ScheduleEventKind
import com.zhelearn.csustplanet.data.schedule.ScheduleText
import com.zhelearn.csustplanet.data.schedule.schoolZone
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@get:StringRes
internal val ScheduleEventKind.titleRes: Int
    get() = when (this) {
        ScheduleEventKind.Course -> R.string.schedule_kind_course
        ScheduleEventKind.PhysicsExperiment -> R.string.schedule_kind_physics
        ScheduleEventKind.Exam -> R.string.schedule_kind_exam
        ScheduleEventKind.Assignment -> R.string.schedule_kind_assignment
        ScheduleEventKind.ChaoxingAssignment -> R.string.schedule_kind_chaoxing
        ScheduleEventKind.Electricity -> R.string.schedule_kind_electricity
        ScheduleEventKind.Custom -> R.string.schedule_kind_custom
    }

internal val ScheduleEventKind.tint: Color
    get() = when (this) {
        ScheduleEventKind.Course -> Color(0xFF3578D4)
        ScheduleEventKind.PhysicsExperiment -> Color(0xFF138C86)
        ScheduleEventKind.Exam -> Color(0xFFD27916)
        ScheduleEventKind.Assignment -> Color(0xFF8854C6)
        ScheduleEventKind.ChaoxingAssignment -> Color(0xFFD34545)
        ScheduleEventKind.Electricity -> Color(0xFF358A4A)
        ScheduleEventKind.Custom -> Color(0xFF545CC8)
    }

private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.SIMPLIFIED_CHINESE).withZone(schoolZone)
private val weekdayFormatter = DateTimeFormatter.ofPattern("EEE", Locale.SIMPLIFIED_CHINESE)

@Composable
internal fun scheduleDayText(date: LocalDate): String {
    val pattern = stringResource(R.string.schedule_date_pattern)
    val formatter = remember(pattern) { DateTimeFormatter.ofPattern(pattern, Locale.SIMPLIFIED_CHINESE) }
    return formatter.format(date)
}

@Composable
internal fun scheduleDetailDayText(date: LocalDate): String {
    val pattern = stringResource(R.string.schedule_detail_date_pattern)
    val formatter = remember(pattern) { DateTimeFormatter.ofPattern(pattern, Locale.SIMPLIFIED_CHINESE) }
    return formatter.format(date)
}

@Composable
internal fun scheduleText(text: ScheduleText): String = when (text) {
    is ScheduleText.Literal -> text.value
    is ScheduleText.Resource -> stringResource(text.id, *text.arguments.toTypedArray())
    is ScheduleText.Date -> scheduleFormattedDate(text.value, R.string.schedule_detail_date_pattern)
    is ScheduleText.DateTime -> scheduleFormattedDate(text.value, R.string.schedule_detail_datetime_pattern)
    is ScheduleText.WeekdayDateTime -> scheduleFormattedDate(text.value, R.string.schedule_detail_weekday_datetime_pattern)
}

@Composable
private fun scheduleFormattedDate(date: Instant, @StringRes formatRes: Int): String {
    val pattern = stringResource(formatRes)
    val formatter = remember(pattern) { DateTimeFormatter.ofPattern(pattern, Locale.SIMPLIFIED_CHINESE).withZone(schoolZone) }
    return formatter.format(date)
}

internal fun scheduleTimeText(date: Instant): String = timeFormatter.format(date)
internal fun scheduleWeekdayText(date: LocalDate): String = weekdayFormatter.format(date)
