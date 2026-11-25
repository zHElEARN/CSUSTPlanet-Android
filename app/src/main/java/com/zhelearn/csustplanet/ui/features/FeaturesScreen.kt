package com.zhelearn.csustplanet.ui.features

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VpnLock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.GradeQueryRoute
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.features.chaoxing.ChaoxingAssignmentsRoute
import com.zhelearn.csustplanet.ui.features.schedule.CourseScheduleRoute
import com.zhelearn.csustplanet.ui.features.electricity.ElectricityRoute
import com.zhelearn.csustplanet.ui.features.recharge.ElectricityRechargeRoute
import com.zhelearn.csustplanet.ui.features.webvpn.WebVpnConverterRoute
import com.zhelearn.csustplanet.ui.features.examquery.ExamQueryRoute
import com.zhelearn.csustplanet.ui.features.examquery.ExamQueryType
import com.zhelearn.csustplanet.ui.features.exams.ExamScheduleRoute
import com.zhelearn.csustplanet.ui.features.grades.GradeAnalysisRoute

private data class FeatureEntry(
    @get:StringRes val titleRes: Int,
    val icon: ImageVector,
    val route: NavKey? = null,
)

private data class FeatureGroup(
    @get:StringRes val titleRes: Int,
    val entries: List<FeatureEntry>,
)

private val featureGroups = listOf(
    FeatureGroup(
        R.string.features_learning,
        listOf(
            FeatureEntry(R.string.feature_timetable, Icons.Outlined.DateRange, CourseScheduleRoute),
            FeatureEntry(R.string.feature_courses, Icons.AutoMirrored.Outlined.MenuBook),
            FeatureEntry(R.string.feature_assignments, Icons.AutoMirrored.Outlined.Assignment),
            FeatureEntry(
                R.string.feature_chaoxing_assignments,
                Icons.Outlined.AssignmentTurnedIn,
                ChaoxingAssignmentsRoute,
            ),
        ),
    ),
    FeatureGroup(
        R.string.features_grades_and_exams,
        listOf(
            FeatureEntry(R.string.feature_grades, Icons.Outlined.Search, GradeQueryRoute),
            FeatureEntry(R.string.feature_grade_analysis, Icons.Outlined.Analytics, GradeAnalysisRoute),
            FeatureEntry(R.string.feature_exam_schedule, Icons.AutoMirrored.Outlined.FactCheck, ExamScheduleRoute),
        ),
    ),
    FeatureGroup(
        R.string.features_campus_tools,
        listOf(
            FeatureEntry(R.string.feature_electricity, Icons.Outlined.Bolt, ElectricityRoute),
            FeatureEntry(R.string.feature_available_classrooms, Icons.Outlined.MeetingRoom),
            FeatureEntry(R.string.feature_campus_map, Icons.Outlined.Map),
            FeatureEntry(R.string.feature_school_calendar, Icons.Outlined.Event),
            FeatureEntry(R.string.feature_electricity_recharge, Icons.Outlined.Payments, ElectricityRechargeRoute),
            FeatureEntry(R.string.feature_webvpn, Icons.Outlined.VpnLock, WebVpnConverterRoute),
            FeatureEntry(R.string.feature_evaluation, Icons.Outlined.RateReview),
        ),
    ),
    FeatureGroup(
        R.string.features_physics,
        listOf(
            FeatureEntry(R.string.feature_lab_schedule, Icons.Outlined.Science),
            FeatureEntry(R.string.feature_lab_grades, Icons.Outlined.Assessment),
        ),
    ),
    FeatureGroup(
        R.string.features_other_exams,
        listOf(
            FeatureEntry(R.string.feature_cet, Icons.Outlined.Translate, ExamQueryRoute(ExamQueryType.Cet)),
            FeatureEntry(R.string.feature_mandarin, Icons.Outlined.RecordVoiceOver, ExamQueryRoute(ExamQueryType.Mandarin)),
            FeatureEntry(R.string.feature_ncre, Icons.Outlined.Computer, ExamQueryRoute(ExamQueryType.Ncre)),
        ),
    ),
)

@Composable
internal fun FeaturesScreen(onOpenFeature: (NavKey) -> Unit, modifier: Modifier = Modifier) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 136.dp),
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        featureGroups.forEach { group ->
            item(key = group.titleRes, span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = stringResource(group.titleRes),
                    modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            items(group.entries, key = { it.titleRes }) { entry ->
                FeatureCard(entry, onClick = entry.route?.let { route -> { onOpenFeature(route) } })
            }
        }
    }
}

@Composable
private fun FeatureCard(entry: FeatureEntry, onClick: (() -> Unit)?) {
    val modifier = Modifier.fillMaxWidth()
    val shape = MaterialTheme.shapes.large
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    val content: @Composable ColumnScope.() -> Unit = {
        Column(
            modifier = Modifier.heightIn(min = 108.dp).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.medium),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Text(text = stringResource(entry.titleRes), style = MaterialTheme.typography.titleMedium)
        }
    }
    if (onClick == null) {
        Card(modifier = modifier, shape = shape, colors = colors, content = content)
    } else {
        Card(onClick = onClick, modifier = modifier, shape = shape, colors = colors, content = content)
    }
}
