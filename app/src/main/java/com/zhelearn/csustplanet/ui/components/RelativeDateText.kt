package com.zhelearn.csustplanet.ui.components

import android.icu.text.RelativeDateTimeFormatter
import android.icu.text.RelativeDateTimeFormatter.RelativeDateTimeUnit
import java.time.Duration
import java.time.Instant
import java.time.Period
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Localized named relative time, shared by assignment screens. */
internal fun relativeDateText(date: Instant, now: Instant, locale: Locale = Locale.getDefault()): String {
    val zone = ZoneId.systemDefault()
    val targetDay = date.atZone(zone).toLocalDate()
    val currentDay = now.atZone(zone).toLocalDate()
    val duration = Duration.between(now, date).seconds
    val absolute = abs(duration)
    val period = Period.between(minOf(currentDay, targetDay), maxOf(currentDay, targetDay))
    val sign = if (duration < 0) -1 else 1
    val (value, unit) = when {
        period.years > 0 -> period.years to RelativeDateTimeUnit.YEAR
        period.months > 0 -> period.months to RelativeDateTimeUnit.MONTH
        absolute >= 7 * 86400L -> (absolute / (7.0 * 86400)).roundToInt() to RelativeDateTimeUnit.WEEK
        absolute >= 86400L -> (absolute / 86400L).toInt() to RelativeDateTimeUnit.DAY
        absolute >= 3570L -> (absolute / 3600.0).roundToInt() to RelativeDateTimeUnit.HOUR
        absolute >= 60L -> (absolute / 60.0).roundToInt() to RelativeDateTimeUnit.MINUTE
        else -> absolute.toInt() to RelativeDateTimeUnit.SECOND
    }
    return RelativeDateTimeFormatter.getInstance(android.icu.util.ULocale.forLocale(locale), null, RelativeDateTimeFormatter.Style.SHORT, android.icu.text.DisplayContext.CAPITALIZATION_NONE)
        .format((sign * value).toDouble(), unit)
}
