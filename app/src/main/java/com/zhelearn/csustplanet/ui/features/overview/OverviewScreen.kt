package com.zhelearn.csustplanet.ui.features.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.overview.OverviewCard
import com.zhelearn.csustplanet.data.overview.OverviewSettings
import com.zhelearn.csustplanet.ui.components.centeredContentWidth
import com.zhelearn.csustplanet.ui.features.announcement.AnnouncementOverviewCard
import com.zhelearn.csustplanet.data.schedule.ScheduledOccurrence
import com.zhelearn.csustplanet.ui.features.schedule.CourseScheduleDetailSheet
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun OverviewScreen(
    state: OverviewState,
    settings: OverviewSettings,
    settingsSaving: Boolean,
    onGradeHidden: (Boolean) -> Unit,
    onDormHidden: (Boolean) -> Unit,
    announcementState: AnnouncementOverviewState,
    onOpenAnnouncements: () -> Unit,
    onMarkAnnouncementsRead: () -> Unit,
    gradeState: GradeOverviewState,
    dormState: DormOverviewState,
    assignmentsState: AssignmentsOverviewState,
    chaoxingState: ChaoxingOverviewState,
    examState: ExamOverviewState,
    onOpenSchedule: () -> Unit,
    onOpenGrades: () -> Unit,
    onOpenDorm: (Long?) -> Unit,
    onOpenAssignments: () -> Unit,
    onOpenChaoxing: () -> Unit,
    onOpenExams: () -> Unit,
    onRefreshGrades: () -> Unit,
    onRefreshDorm: () -> Unit,
    onRefreshAssignments: () -> Unit,
    onRefreshChaoxing: () -> Unit,
    onRefreshExams: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selected by remember { mutableStateOf<ScheduledOccurrence?>(null) }
    Column(
        modifier = modifier.fillMaxSize()
            .centeredContentWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        settings.order.forEach { card ->
            key(card) {
                when (card) {
                    OverviewCard.Course -> CourseOverviewCard(state, onOpenSchedule, onSelectCourse = { selected = it })
                    OverviewCard.Grade -> GradeOverviewCard(gradeState, settings.gradeHidden, !settingsSaving, { onGradeHidden(!settings.gradeHidden) }, onOpenGrades, onRefreshGrades)
                    OverviewCard.Dorm -> DormOverviewCard(dormState, settings.dormHidden, !settingsSaving, { onDormHidden(!settings.dormHidden) }, { onOpenDorm(dormState.dorm?.id) }, onRefreshDorm)
                    OverviewCard.Assignments -> AssignmentsOverviewCard(assignmentsState, onOpenAssignments, onRefreshAssignments)
                    OverviewCard.ChaoxingAssignments -> ChaoxingOverviewCard(chaoxingState, onOpenChaoxing, onRefreshChaoxing)
                    OverviewCard.Exam -> ExamOverviewCard(examState, onOpenExams, onRefreshExams)
                    OverviewCard.Announcement -> AnnouncementOverviewCard(announcementState, onOpenAnnouncements, onMarkAnnouncementsRead)
                }
            }
        }
    }
    selected?.let { CourseScheduleDetailSheet(it) { selected = null } }
}

@Composable
internal fun overviewSubtitle(state: OverviewState): String {
    val date = state.date.format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.SIMPLIFIED_CHINESE))
    return state.week?.let { stringResource(R.string.overview_date_week, date, it) } ?: date
}
