package com.zhelearn.csustplanet.ui.features.grades

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhelearn.csustplanet.R

@Composable
internal fun GradeStatisticsPanel(statistics: GradeStatistics?) {
    val colors = gradeColors()
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            GradeStatistic(
                label = R.string.grades_statistics_gpa,
                value = formatStatistic(statistics?.gpa),
                color = statistics?.gpa?.let(colors::point),
                weight = 0.85f,
            )
            GradeStatistic(
                label = R.string.grades_statistics_average,
                value = formatStatistic(statistics?.averageGrade),
                color = statistics?.averageGrade?.let(colors::score),
            )
            GradeStatistic(
                label = R.string.grades_statistics_weighted_average,
                value = formatStatistic(statistics?.weightedAverageGrade),
                color = statistics?.weightedAverageGrade?.let(colors::score),
                weight = 1.4f,
            )
            GradeStatistic(
                label = R.string.grades_statistics_credits,
                value = statistics?.let { stringResource(R.string.grades_one_decimal_value, it.totalCredits) },
                color = colors.credits,
                weight = 1.2f,
            )
            GradeStatistic(
                label = R.string.grades_statistics_count,
                value = statistics?.let { stringResource(R.string.grades_statistics_count_value, it.totalCourses) },
                color = colors.courseCount,
            )
        }
    }
}

@Composable
private fun RowScope.GradeStatistic(@StringRes label: Int, value: String?, color: Color?, weight: Float = 1f) {
    val labelStyle = MaterialTheme.typography.labelSmall
    val valueStyle = MaterialTheme.typography.titleMedium
    Column(
        modifier = Modifier.weight(weight),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = stringResource(label),
            style = labelStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = labelStyle.fontSize),
        )
        Text(
            text = value ?: stringResource(R.string.grades_statistics_pending),
            style = valueStyle,
            color = if (value != null) color ?: Color.Unspecified else Color.Unspecified,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = valueStyle.fontSize),
        )
    }
}

@Composable
private fun formatStatistic(value: Double?): String? =
    value?.let { stringResource(R.string.grades_statistics_decimal_value, it) }
