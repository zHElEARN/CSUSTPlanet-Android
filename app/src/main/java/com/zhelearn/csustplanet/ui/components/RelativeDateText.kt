package com.zhelearn.csustplanet.ui.components

import android.icu.text.RelativeDateTimeFormatter
import android.icu.text.RelativeDateTimeFormatter.AbsoluteUnit
import android.icu.text.RelativeDateTimeFormatter.Direction
import android.icu.text.RelativeDateTimeFormatter.RelativeUnit
import java.time.Duration
import java.time.Instant
import java.time.Period
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Localized named relative time, shared by assignment screens. */
internal fun relativeDateText(date: Instant, now: Instant, locale: Locale): String {
    val zone = ZoneId.systemDefault()
    val targetTime = date.atZone(zone)
    val currentTime = now.atZone(zone)
    val targetDay = targetTime.toLocalDate()
    val currentDay = currentTime.toLocalDate()
    val duration = Duration.between(now, date).seconds
    val absolute = abs(duration)
    val period = Period.between(minOf(currentDay, targetDay), maxOf(currentDay, targetDay))
    val direction = if (duration < 0) Direction.LAST else Direction.NEXT
    val formatter = RelativeDateTimeFormatter.getInstance(
        android.icu.util.ULocale.forLocale(locale),
        null,
        RelativeDateTimeFormatter.Style.SHORT,
        android.icu.text.DisplayContext.CAPITALIZATION_NONE,
    )
    val (value, unit) = when {
        period.years > 0 -> period.years to RelativeUnit.YEARS
        period.months > 0 -> period.months to RelativeUnit.MONTHS
        absolute >= 7 * 86400L -> (absolute / (7.0 * 86400)).roundToInt() to RelativeUnit.WEEKS
        ChronoUnit.DAYS.between(currentTime, targetTime) != 0L ->
            abs(ChronoUnit.DAYS.between(currentDay, targetDay)).toInt() to RelativeUnit.DAYS
        absolute >= 3570L -> (absolute / 3600.0).roundToInt() to RelativeUnit.HOURS
        absolute >= 60L -> (absolute / 60.0).roundToInt() to RelativeUnit.MINUTES
        else -> absolute.toInt() to RelativeUnit.SECONDS
    }

    if (unit == RelativeUnit.SECONDS && value == 0) {
        return formatter.format(Direction.PLAIN, AbsoluteUnit.NOW)
    }
    val absoluteUnit = when (unit) {
        RelativeUnit.YEARS -> AbsoluteUnit.YEAR
        RelativeUnit.MONTHS -> AbsoluteUnit.MONTH
        RelativeUnit.WEEKS -> AbsoluteUnit.WEEK
        RelativeUnit.DAYS -> AbsoluteUnit.DAY
        else -> null
    }
    if (absoluteUnit != null && value in 1..2) {
        val namedDirection = when {
            duration < 0 && value == 1 -> Direction.LAST
            duration < 0 -> Direction.LAST_2
            value == 1 -> Direction.NEXT
            else -> Direction.NEXT_2
        }
        formatter.format(namedDirection, absoluteUnit)?.let { return it }
    }
    return formatter.format(value.toDouble(), direction, unit)
}
