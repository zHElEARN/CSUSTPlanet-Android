package com.zhelearn.csustplanet.ui.features.overview

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LayersClear
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.overview.OverviewCard
import com.zhelearn.csustplanet.data.overview.OverviewSettings
import com.zhelearn.csustplanet.ui.components.EmptyState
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
    val visibleCards = settings.visibleCards
    if (visibleCards.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.overview_cards_empty_title),
            description = stringResource(R.string.overview_cards_empty_description),
            icon = Icons.Outlined.LayersClear,
            modifier = modifier.fillMaxSize(),
        )
        return
    }
    var selected by remember { mutableStateOf<ScheduledOccurrence?>(null) }
    OverviewCardsLayout(
        autoSortEnabled = settings.autoSortEnabled,
        modifier = modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        visibleCards.forEach { card ->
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
private fun OverviewCardsLayout(
    autoSortEnabled: Boolean,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val twoColumns = LocalWindowInfo.current.containerDpSize.width >= 940.dp
    val columnCount = if (twoColumns) 2 else 1
    val spacing = if (twoColumns) 24.dp else 16.dp

    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val gap = spacing.roundToPx()
        val columnWidth = ((constraints.maxWidth - gap * (columnCount - 1)) / columnCount).coerceAtLeast(0)
        val cardConstraints = Constraints.fixedWidth(columnWidth)
        val columnHeights = IntArray(columnCount)
        val placements = measurables.mapIndexed { index, measurable ->
            val column = if (autoSortEnabled) columnHeights.indices.minBy { columnHeights[it] } else index % columnCount
            val card = measurable.measure(cardConstraints)
            val position = IntOffset(column * (columnWidth + gap), columnHeights[column])
            columnHeights[column] += card.height + gap
            card to position
        }
        val height = (columnHeights.max() - gap).coerceAtLeast(0)
        layout(constraints.maxWidth, constraints.constrainHeight(height)) {
            placements.forEach { (card, position) -> card.placeRelative(position.x, position.y) }
        }
    }
}

@Composable
internal fun overviewSubtitle(state: OverviewState): String {
    val date = state.date.format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.SIMPLIFIED_CHINESE))
    return state.week?.let { stringResource(R.string.overview_date_week, date, it) } ?: date
}
