package com.zhelearn.csustplanet.ui.components

import android.text.format.DateUtils
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

internal enum class RelativeDateStyle {
    Secondary,
    Overdue,
    Today,
    Tomorrow,
    DayAfterTomorrow,
    Upcoming;

    companion object {
        fun assignment(remainingMillis: Long, isCompleted: Boolean): RelativeDateStyle = when {
            isCompleted -> Secondary
            remainingMillis < 0 -> Overdue
            remainingMillis < DateUtils.DAY_IN_MILLIS -> Today
            remainingMillis < 2 * DateUtils.DAY_IN_MILLIS -> Tomorrow
            remainingMillis < 3 * DateUtils.DAY_IN_MILLIS -> DayAfterTomorrow
            else -> Upcoming
        }

        fun scheduled(daysLeft: Long): RelativeDateStyle = when {
            daysLeft < 0 -> Overdue
            daysLeft == 0L -> Today
            daysLeft == 1L -> Tomorrow
            daysLeft == 2L -> DayAfterTomorrow
            else -> Upcoming
        }
    }
}

@Composable
internal fun RelativeDateStyle.accentColor(): Color = when (this) {
    RelativeDateStyle.Secondary -> MaterialTheme.colorScheme.onSurfaceVariant
    RelativeDateStyle.Overdue, RelativeDateStyle.Today -> MaterialTheme.colorScheme.error
    RelativeDateStyle.Tomorrow -> Color(0xFFB9610C)
    RelativeDateStyle.DayAfterTomorrow -> Color(0xFF278447)
    RelativeDateStyle.Upcoming -> Color(0xFF2969C9)
}
