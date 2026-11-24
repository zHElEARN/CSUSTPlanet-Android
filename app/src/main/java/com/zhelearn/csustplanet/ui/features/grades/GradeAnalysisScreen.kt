package com.zhelearn.csustplanet.ui.features.grades

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.auth.AuthAction
import com.zhelearn.csustplanet.ui.auth.AuthUiState
import kotlin.math.ceil
import kotlin.math.floor

private enum class TrendMetric(@get:StringRes val label: Int) {
    AverageGrade(R.string.grades_statistics_average),
    Gpa(R.string.grades_statistics_gpa),
}

private enum class DistributionMetric(@get:StringRes val label: Int) {
    GradePoint(R.string.grades_detail_points),
    GradeRange(R.string.grades_analysis_grade_range),
}

private val GradeRanges = mapOf(
    4.0 to "90-100",
    3.7 to "85-89",
    3.3 to "82-84",
    3.0 to "78-81",
    2.7 to "75-77",
    2.3 to "72-74",
    2.0 to "68-71",
    1.7 to "66-67",
    1.3 to "64-65",
    1.0 to "60-63",
    0.0 to "≤59",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GradeAnalysisScreen(
    state: GradesUiState,
    authState: AuthUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onErrorShown: () -> Unit,
) {
    val account = authState.account
    val isCurrentAccount = account?.username == state.username
    val results = state.results?.takeIf { account != null && isCurrentAccount && it.statistics.totalCourses > 0 }
    val canRefresh = isCurrentAccount && authState.action == null
    val snackbarHost = remember { SnackbarHostState() }
    val pullState = rememberPullToRefreshState()
    var trendMetric by rememberSaveable { mutableStateOf(TrendMetric.AverageGrade) }
    var distributionMetric by rememberSaveable { mutableStateOf(DistributionMetric.GradePoint) }

    GradeSnackbarMessage(snackbarHost, state.errorRes.takeIf { isCurrentAccount }, onErrorShown)

    Scaffold(
        topBar = {
            GradeTopBar(title = stringResource(R.string.feature_grade_analysis), onBack = onBack) {
                IconButton(onClick = onRefresh, enabled = canRefresh && !state.isLoading) {
                    Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.grades_analysis_refresh))
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        val modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
        when {
            authState.action == AuthAction.Restore || !isCurrentAccount -> GradeLoading(modifier)
            else -> Box(
                modifier = modifier.pullToRefresh(
                    isRefreshing = state.isLoading,
                    state = pullState,
                    enabled = canRefresh,
                    onRefresh = onRefresh,
                ),
                contentAlignment = Alignment.TopCenter,
            ) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (results != null) {
                        item { LearningOverview(results) }
                        item { SemesterTrend(results.semesters.asReversed(), trendMetric) { trendMetric = it } }
                        item {
                            GradePointDistribution(results.gradePointDistribution, distributionMetric) {
                                distributionMetric = it
                            }
                        }
                    } else if (!state.isLoading) {
                        item { GradeStatus(R.string.grades_empty, Modifier.fillParentMaxSize()) }
                    }
                }
                PullToRefreshDefaults.Indicator(
                    state = pullState,
                    isRefreshing = state.isLoading,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        }
    }
}

@Composable
private fun LearningOverview(results: GradeResults) {
    val colors = gradeColors()
    val statistics = results.statistics
    GradeAnalysisCard(R.string.grades_analysis_overview) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OverviewMetric(
                R.string.grades_statistics_count, statistics.totalCourses.toString(), colors.courseCount,
                Modifier.weight(1f),
            )
            OverviewMetric(
                R.string.grades_analysis_total_credits,
                stringResource(R.string.grades_one_decimal_value, statistics.totalCredits),
                colors.credits,
                Modifier.weight(1f),
            )
            OverviewMetric(
                R.string.grades_analysis_total_hours,
                results.totalHours?.toString() ?: stringResource(R.string.grades_statistics_pending),
                MaterialTheme.colorScheme.onSurface,
                Modifier.weight(1f),
            )
        }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OverviewMetric(
                R.string.grades_statistics_average,
                stringResource(R.string.grades_statistics_decimal_value, statistics.averageGrade),
                colors.score(statistics.averageGrade),
                Modifier.weight(1f),
            )
            OverviewMetric(
                R.string.grades_statistics_weighted_average,
                stringResource(R.string.grades_statistics_decimal_value, statistics.weightedAverageGrade),
                colors.score(statistics.weightedAverageGrade),
                Modifier.weight(1f),
            )
            OverviewMetric(
                R.string.grades_analysis_average_gpa,
                stringResource(R.string.grades_statistics_decimal_value, statistics.gpa),
                colors.point(statistics.gpa),
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun OverviewMetric(@StringRes title: Int, value: String, color: Color, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(title),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
        )
        Text(
            text = value,
            color = color,
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun SemesterTrend(semesters: List<SemesterGrades>, metric: TrendMetric, onMetricChange: (TrendMetric) -> Unit) {
    val colors = gradeColors()
    val showAverage = metric == TrendMetric.AverageGrade
    val valueFormat = if (showAverage) R.string.grades_one_decimal_value else R.string.grades_statistics_decimal_value
    val points = semesters.map { semester ->
        val value = if (showAverage) semester.averageGrade else semester.gpa
        GradeChartPoint(
            label = semester.semester,
            value = value,
            displayValue = stringResource(valueFormat, value),
            color = if (showAverage) colors.score(value) else colors.point(value),
        )
    }
    val ticks = trendTicks(points, if (showAverage) 5.0 else 0.25, if (showAverage) 100.0 else 4.0).map {
        GradeChartTick(it, if (showAverage) it.toInt().toString() else stringResource(valueFormat, it))
    }

    GradeAnalysisCard(R.string.grades_analysis_semester_trend) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            TrendMetric.entries.forEachIndexed { index, item ->
                SegmentedButton(
                    selected = item == metric,
                    onClick = { onMetricChange(item) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = TrendMetric.entries.size),
                ) { Text(stringResource(item.label)) }
            }
        }
        GradeTrendChart(points, ticks)
    }
}

private fun trendTicks(points: List<GradeChartPoint>, unit: Double, scaleMaximum: Double): List<Double> {
    val minimum = points.minOf { it.value }
    val maximum = points.maxOf { it.value }
    val step = ceil((maximum - minimum) / (4 * unit)).coerceAtLeast(1.0) * unit
    val lastDataTick = ceil(maximum / step).toInt()
    val lastScaleTick = floor(scaleMaximum / step).toInt().coerceAtLeast(lastDataTick)
    val firstTick = minOf(floor(minimum / step).toInt(), (lastScaleTick - 4).coerceAtLeast(0))
    val lastTick = maxOf(lastDataTick, firstTick + 4)
    return (firstTick..lastTick).map { it * step }
}

@Composable
private fun GradePointDistribution(
    buckets: List<GradePointBucket>,
    metric: DistributionMetric,
    onMetricChange: (DistributionMetric) -> Unit,
) {
    val colors = gradeColors()
    val points = buckets.map { bucket ->
        val label = if (metric == DistributionMetric.GradePoint) {
            stringResource(R.string.grades_one_decimal_value, bucket.gradePoint)
        } else {
            GradeRanges[bucket.gradePoint] ?: stringResource(R.string.grades_statistics_pending)
        }
        GradeChartPoint(
            label = label,
            value = bucket.courseCount.toDouble(),
            displayValue = bucket.courseCount.toString(),
            color = colors.point(bucket.gradePoint),
        )
    }
    val step = ceil(buckets.maxOf { it.courseCount } / 4.0).toInt().coerceAtLeast(1)
    val ticks = (0..4).map { GradeChartTick((it * step).toDouble(), (it * step).toString()) }

    GradeAnalysisCard(R.string.grades_analysis_distribution) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            DistributionMetric.entries.forEachIndexed { index, item ->
                SegmentedButton(
                    selected = item == metric,
                    onClick = { onMetricChange(item) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = DistributionMetric.entries.size),
                ) { Text(stringResource(item.label)) }
            }
        }
        GradeDistributionChart(points, ticks)
    }
}

@Composable
private fun GradeAnalysisCard(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            content()
        }
    }
}
