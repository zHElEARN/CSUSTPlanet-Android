package com.zhelearn.csustplanet.ui.features.grades

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zhelearn.csustkit.GradeDetail
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.grades.GradeRecord

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GradeDetailScreen(
    grade: GradeRecord?,
    state: GradeDetailUiState,
    isRestoring: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onErrorShown: () -> Unit,
) {
    val canRefresh = grade?.detailSource != null
    val pullToRefreshState = rememberPullToRefreshState()
    val snackbarHost = remember { SnackbarHostState() }
    val errorMessage = state.errorRes?.let { stringResource(it) }
    LaunchedEffect(errorMessage) {
        if (errorMessage != null) {
            snackbarHost.showSnackbar(errorMessage)
            onErrorShown()
        }
    }

    Scaffold(
        topBar = {
            GradeTopBar(title = stringResource(R.string.grades_detail), onBack = onBack) {
                if (canRefresh) {
                    IconButton(onClick = onRefresh, enabled = !state.isLoading) {
                        Icon(Icons.Outlined.Refresh, stringResource(R.string.grades_detail_refresh))
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        val contentModifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
        when {
            grade != null -> Box(
                modifier = contentModifier.pullToRefresh(
                    isRefreshing = state.isLoading,
                    state = pullToRefreshState,
                    enabled = canRefresh,
                    onRefresh = onRefresh,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    GradeSummary(grade)
                    state.detail?.let { GradeDistribution(it) }
                    GradeCourseInformation(grade)
                }
                PullToRefreshDefaults.Indicator(
                    state = pullToRefreshState,
                    isRefreshing = state.isLoading,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
            isRestoring -> GradeLoading(contentModifier)
            else -> GradeStatus(R.string.grades_sign_in_required, contentModifier, isError = false)
        }
    }
}

@Composable
private fun GradeSummary(grade: GradeRecord) {
    val colors = gradeColors()
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text(
            text = grade.courseName,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            maxItemsInEachRow = 4,
        ) {
            val metricModifier = Modifier.widthIn(min = 56.dp).weight(1f)
            GradeSummaryMetric(
                label = R.string.grades_detail_total,
                value = grade.grade.toString(),
                modifier = metricModifier,
                color = colors.score(grade.grade.toDouble()),
            )
            GradeSummaryMetric(
                label = R.string.grades_detail_points,
                value = stringResource(R.string.grades_one_decimal_value, grade.gradePoint),
                modifier = metricModifier,
                color = colors.point(grade.gradePoint),
            )
            GradeSummaryMetric(
                label = R.string.grades_detail_credit,
                value = stringResource(R.string.grades_one_decimal_value, grade.credit),
                modifier = metricModifier,
            )
            grade.detailSource?.let {
                GradeSummaryMetric(R.string.grades_detail_hours, it.totalHours.toString(), metricModifier)
            }
        }
    }
}

@Composable
private fun GradeSummaryMetric(
    @StringRes label: Int,
    value: String,
    modifier: Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = color,
        )
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GradeDistribution(detail: GradeDetail) {
    val components = detail.components.filter { it.ratio > 0 }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.grades_detail_distribution),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        GradeDetailCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GradeDistributionRing(components, Modifier.size(140.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.grades_detail_total),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.grades_detail_total_out_of, detail.totalGrade),
                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (components.isNotEmpty()) {
                HorizontalDivider()
                components.forEachIndexed { index, component ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(10.dp).background(gradeRingColor(index), CircleShape))
                        Text(
                            text = stringResource(
                                R.string.grades_detail_component,
                                component.componentType,
                                component.ratio,
                            ),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = stringResource(R.string.grades_detail_component_out_of, component.grade),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GradeCourseInformation(grade: GradeRecord) {
    GradeDetailCard {
        val source = grade.detailSource
        GradeInfoRow(R.string.grades_detail_course_id, grade.courseId)
        GradeInfoRow(R.string.grades_detail_semester, grade.semester)
        if (grade.groupName.isNotEmpty()) GradeInfoRow(R.string.grades_detail_group, grade.groupName)
        if (source != null) {
            GradeInfoRow(R.string.grades_detail_study_mode, source.studyMode)
            GradeInfoRow(R.string.grades_detail_course_nature, source.courseNature)
            if (source.courseCategory.isNotEmpty()) {
                GradeInfoRow(R.string.grades_detail_course_category, source.courseCategory)
            }
        }
        GradeInfoRow(R.string.grades_detail_course_attribute, grade.courseAttribute)
        if (source != null) {
            GradeInfoRow(R.string.grades_detail_assessment_method, source.assessmentMethod)
            GradeInfoRow(R.string.grades_detail_exam_nature, source.examNature)
        }
    }
}

@Composable
private fun GradeInfoRow(@StringRes label: Int, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun GradeDetailCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
        }
    }
}
