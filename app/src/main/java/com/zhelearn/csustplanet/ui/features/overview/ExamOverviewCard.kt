package com.zhelearn.csustplanet.ui.features.overview

import android.icu.text.DateTimePatternGenerator
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.exams.ExamRecord
import com.zhelearn.csustplanet.ui.components.CenteredLoadingIndicator
import com.zhelearn.csustplanet.ui.components.EmptyState
import com.zhelearn.csustplanet.ui.components.LastUpdatedText
import com.zhelearn.csustplanet.ui.components.RelativeDateBadge
import com.zhelearn.csustplanet.ui.components.RelativeDateStyle
import com.zhelearn.csustplanet.ui.components.accentColor
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

@Composable
internal fun ExamOverviewCard(state: ExamOverviewState, onOpen: () -> Unit, onRefresh: () -> Unit) {
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.feature_exam_schedule), Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                state.cachedAt?.let { LastUpdatedText(it, modifier = Modifier.padding(start = 8.dp)) }
                IconButton(onClick = onRefresh, enabled = !state.loading) {
                    if (state.loading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.exam_schedule_refresh))
                }
            }
            val exams = state.exams.orEmpty()
            when {
                state.exams == null && state.loading -> CenteredLoadingIndicator(Modifier.fillMaxWidth().height(56.dp))
                exams.isEmpty() -> EmptyState(R.string.exam_schedule_empty, Modifier.fillMaxWidth())
                else -> Column(Modifier.fillMaxWidth().padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    exams.forEach { exam -> ExamOverviewRow(exam, state.nowMillis) }
                }
            }
        }
    }
}

@Composable
private fun ExamOverviewRow(exam: ExamRecord, now: Long) {
    val zone = ZoneId.systemDefault()
    val days = ChronoUnit.DAYS.between(
        Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),
        Instant.ofEpochMilli(exam.startsAtMillis).atZone(zone).toLocalDate(),
    )
    val badge = when (days) {
        0L -> stringResource(R.string.exam_schedule_today)
        1L -> stringResource(R.string.exam_schedule_tomorrow)
        2L -> stringResource(R.string.exam_schedule_day_after_tomorrow)
        else -> stringResource(R.string.exam_schedule_days_left, days)
    }
    val style = RelativeDateStyle.scheduled(days)
    val accent = style.accentColor()
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(accent, RoundedCornerShape(2.dp)))
        Surface(modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium, color = accent.copy(alpha = 0.1f)) {
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(exam.courseName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(exam.examRoom.ifEmpty { stringResource(R.string.overview_exam_location_pending) },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RelativeDateBadge(badge, style)
                    Text(
                        stringResource(R.string.overview_exam_time_range,
                            overviewDateTime(exam.startsAtMillis), overviewTime(exam.endsAtMillis)),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun overviewDateTime(millis: Long): String {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.ROOT
    val formatter = remember(locale) {
        val pattern = DateTimePatternGenerator.getInstance(locale).getBestPattern("MMMdHm")
        DateTimeFormatter.ofPattern(pattern, locale)
    }
    return formatter.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
}

@Composable
private fun overviewTime(millis: Long): String {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.ROOT
    val formatter = remember(locale) {
        val pattern = DateTimePatternGenerator.getInstance(locale).getBestPattern("Hm")
        DateTimeFormatter.ofPattern(pattern, locale)
    }
    return formatter.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
}
