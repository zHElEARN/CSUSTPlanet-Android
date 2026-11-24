package com.zhelearn.csustplanet.ui.features.grades

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R

private data class GradeStatistic(@get:StringRes val label: Int, val value: String?)

@Composable
internal fun GradeStatisticsPanel(statistics: GradeStatistics?) {
    val metrics = listOf(
        GradeStatistic(R.string.grades_statistics_gpa, formatStatistic(statistics?.gpa)),
        GradeStatistic(R.string.grades_statistics_average, formatStatistic(statistics?.averageGrade)),
        GradeStatistic(R.string.grades_statistics_weighted_average, formatStatistic(statistics?.weightedAverageGrade)),
        GradeStatistic(
            R.string.grades_statistics_credits,
            statistics?.let { stringResource(R.string.grades_statistics_credit_value, it.totalCredits) },
        ),
        GradeStatistic(
            R.string.grades_statistics_count,
            statistics?.let { stringResource(R.string.grades_statistics_count_value, it.totalCourses) },
        ),
    )
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        BoxWithConstraints(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            val columns = if (maxWidth / LocalDensity.current.fontScale >= 460.dp) 5 else 3
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                metrics.chunked(columns).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEach { metric ->
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = stringResource(metric.label),
                                    style = MaterialTheme.typography.labelMedium,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = metric.value ?: stringResource(R.string.grades_statistics_pending),
                                    style = MaterialTheme.typography.titleMedium,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun formatStatistic(value: Double?): String? =
    value?.let { stringResource(R.string.grades_statistics_decimal_value, it) }
