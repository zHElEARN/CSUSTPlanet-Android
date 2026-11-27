package com.zhelearn.csustplanet.ui.features

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.GradeQueryRoute
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.features.campusmap.CampusMapRoute
import com.zhelearn.csustplanet.ui.features.calendar.SchoolCalendarRoute
import com.zhelearn.csustplanet.ui.features.eval.EvalRoute
import com.zhelearn.csustplanet.ui.features.physics.PhysicsScheduleRoute
import com.zhelearn.csustplanet.ui.features.physics.PhysicsGradesRoute
import com.zhelearn.csustplanet.ui.features.classrooms.ClassroomRoute
import com.zhelearn.csustplanet.ui.features.mooc.CoursesRoute
import com.zhelearn.csustplanet.ui.features.mooc.AssignmentsRoute
import com.zhelearn.csustplanet.ui.features.chaoxing.ChaoxingAssignmentsRoute
import com.zhelearn.csustplanet.ui.features.electricity.ElectricityRoute
import com.zhelearn.csustplanet.ui.features.examquery.ExamQueryRoute
import com.zhelearn.csustplanet.ui.features.examquery.ExamQueryType
import com.zhelearn.csustplanet.ui.features.exams.ExamScheduleRoute
import com.zhelearn.csustplanet.ui.features.grades.GradeAnalysisRoute
import com.zhelearn.csustplanet.ui.features.recharge.ElectricityRechargeRoute
import com.zhelearn.csustplanet.ui.features.schedule.CourseScheduleRoute
import com.zhelearn.csustplanet.ui.features.webvpn.WebVpnConverterRoute

private data class FeatureEntry(
    @get:StringRes val titleRes: Int,
    val icon: ImageVector,
    val color: Color,
    val route: NavKey? = null,
)

private data class FeatureGroup(
    @get:StringRes val titleRes: Int,
    val entries: List<FeatureEntry>,
    val featured: Boolean = false,
)

private val Purple = Color(0xFF7C4DCC)
private val Indigo = Color(0xFF5657B9)
private val Red = Color(0xFFC83D4D)
private val Teal = Color(0xFF087E80)
private val Blue = Color(0xFF2969C9)
private val Green = Color(0xFF278447)
private val Orange = Color(0xFFB9610C)

private val featureGroups = listOf(
    FeatureGroup(R.string.features_learning, listOf(
        FeatureEntry(R.string.feature_timetable, Icons.Outlined.DateRange, Purple, CourseScheduleRoute),
        FeatureEntry(R.string.feature_courses, Icons.AutoMirrored.Outlined.MenuBook, Indigo, CoursesRoute),
        FeatureEntry(R.string.feature_assignments, Icons.AutoMirrored.Outlined.Assignment, Red, AssignmentsRoute),
        FeatureEntry(R.string.feature_chaoxing_assignments, Icons.Outlined.AssignmentTurnedIn, Teal, ChaoxingAssignmentsRoute),
    ), featured = true),
    FeatureGroup(R.string.features_grades_and_exams, listOf(
        FeatureEntry(R.string.feature_grades, Icons.Outlined.Search, Blue, GradeQueryRoute),
        FeatureEntry(R.string.feature_grade_analysis, Icons.Outlined.Analytics, Green, GradeAnalysisRoute),
        FeatureEntry(R.string.feature_exam_schedule, Icons.AutoMirrored.Outlined.FactCheck, Orange, ExamScheduleRoute),
    ), featured = true),
    FeatureGroup(R.string.features_campus_tools, listOf(
        FeatureEntry(R.string.feature_electricity, Icons.Outlined.Bolt, Color(0xFFA66A00), ElectricityRoute),
        FeatureEntry(R.string.feature_available_classrooms, Icons.Outlined.MeetingRoom, Blue, ClassroomRoute),
        FeatureEntry(R.string.feature_campus_map, Icons.Outlined.Map, Color(0xFF168672), CampusMapRoute),
        FeatureEntry(R.string.feature_school_calendar, Icons.Outlined.Event, Color(0xFFC74879), SchoolCalendarRoute),
        FeatureEntry(R.string.feature_electricity_recharge, Icons.Outlined.Payments, Color(0xFF087E97), ElectricityRechargeRoute),
        FeatureEntry(R.string.feature_webvpn, Icons.Outlined.VpnLock, Color(0xFF626A79), WebVpnConverterRoute),
        FeatureEntry(R.string.feature_evaluation, Icons.Outlined.RateReview, Green, EvalRoute),
    )),
    FeatureGroup(R.string.features_physics, listOf(
        FeatureEntry(R.string.feature_lab_schedule, Icons.Outlined.Science, Purple, PhysicsScheduleRoute),
        FeatureEntry(R.string.feature_lab_grades, Icons.Outlined.Assessment, Purple, PhysicsGradesRoute),
    )),
    FeatureGroup(R.string.features_other_exams, listOf(
        FeatureEntry(R.string.feature_cet, Icons.Outlined.Translate, Indigo, ExamQueryRoute(ExamQueryType.Cet)),
        FeatureEntry(R.string.feature_mandarin, Icons.Outlined.RecordVoiceOver, Indigo, ExamQueryRoute(ExamQueryType.Mandarin)),
        FeatureEntry(R.string.feature_ncre, Icons.Outlined.Computer, Indigo, ExamQueryRoute(ExamQueryType.Ncre)),
    )),
)

@Composable
internal fun FeaturesScreen(onOpenFeature: (NavKey) -> Unit, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            featureGroups.forEach { group ->
                item(key = group.titleRes) {
                    Column(Modifier.padding(bottom = if (group.featured) 16.dp else 0.dp)) {
                        FeatureSection(group, onOpenFeature)
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureSection(group: FeatureGroup, onOpenFeature: (NavKey) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(group.titleRes),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        if (group.featured) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                group.entries.chunked(2).forEach { entries ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        entries.forEach { entry ->
                            FeaturedCard(entry, Modifier.weight(1f), onOpenFeature)
                        }
                        if (entries.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column {
                    group.entries.forEachIndexed { index, entry ->
                        if (index > 0) HorizontalDivider(Modifier.padding(start = 60.dp))
                        FeatureToolRow(entry, onOpenFeature)
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedCard(entry: FeatureEntry, modifier: Modifier, onOpenFeature: (NavKey) -> Unit) {
    val route = entry.route
    Card(
        onClick = { if (route != null) onOpenFeature(route) },
        enabled = route != null,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = entry.color, disabledContainerColor = entry.color),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp)
                .background(Brush.linearGradient(listOf(entry.color.copy(alpha = 0.82f), entry.color)))
                .alpha(if (route == null) 0.55f else 1f).padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(entry.icon, contentDescription = null, modifier = Modifier.size(28.dp), tint = Color.White)
            Spacer(Modifier.height(12.dp))
            Text(stringResource(entry.titleRes), color = Color.White, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FeatureToolRow(entry: FeatureEntry, onOpenFeature: (NavKey) -> Unit) {
    val route = entry.route
    val action = if (route == null) Modifier.semantics { disabled() }
        else Modifier.clickable(role = Role.Button) { onOpenFeature(route) }
    Row(
        modifier = Modifier.fillMaxWidth().then(action).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier.size(28.dp).alpha(if (route == null) 0.5f else 1f)
                .background(Brush.linearGradient(listOf(entry.color.copy(alpha = 0.8f), entry.color)), RoundedCornerShape(7.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(entry.icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
        }
        Text(stringResource(entry.titleRes), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
            color = if (route == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
        if (route != null) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null,
            modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
