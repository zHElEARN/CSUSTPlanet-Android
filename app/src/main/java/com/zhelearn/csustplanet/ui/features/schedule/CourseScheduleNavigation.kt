package com.zhelearn.csustplanet.ui.features.schedule

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.data.calendar.SystemCalendarExporter
import com.zhelearn.csustplanet.data.schedule.CourseScheduleRepository
import com.zhelearn.csustplanet.data.schedule.schoolWeekCount
import kotlinx.serialization.Serializable

@Serializable internal data object CourseScheduleRoute : NavKey
@Serializable internal data object CourseScheduleSettingsRoute : NavKey
@Serializable internal data object CourseScheduleDisplaySettingsRoute : NavKey
@Serializable internal data class CourseScheduleManageRoute(val scheduleId: String) : NavKey
@Serializable internal data class CustomCourseDetailRoute(val scheduleId: String, val courseId: String) : NavKey
@Serializable internal data class QuickAddCustomCourseRoute(
    val scheduleId: String,
    val day: Int,
    val startSection: Int,
    val endSection: Int,
    val week: Int,
) : NavKey

internal fun EntryProviderScope<NavKey>.courseScheduleEntries(
    repository: CourseScheduleRepository,
    calendarExporter: SystemCalendarExporter,
    backStack: NavBackStack<NavKey>,
    onBack: () -> Unit,
) {
    val onOpen: (NavKey) -> Unit = { backStack.add(it) }
    fun popRoute(route: NavKey): () -> Unit = {
        if (backStack.lastOrNull() == route) onBack()
    }
    entry<CourseScheduleRoute> {
        val model = viewModel { CourseScheduleViewModel(repository, calendarExporter) }
        val state by model.state.collectAsStateWithLifecycle()
        CourseScheduleScreen(
            state = state,
            onBack = onBack,
            onRefresh = { model.refresh() },
            onOpenSemesters = model::openSemesters,
            onLoadSemesters = model::loadSemesters,
            onChooseSemester = model::chooseSemester,
            onApplySemester = { model.refresh(state.semesterChoice) },
            onWeek = model::week,
            onErrorShown = model::clearError,
            onNoticeShown = model::clearNotice,
            onOpenCalendarExport = model::openCalendarExportSheet,
            onDismissCalendarExport = model::dismissCalendarExportSheet,
            onExportToCalendar = model::exportToCalendar,
            onOpenSettings = { onOpen(CourseScheduleSettingsRoute) },
            onOpenDisplaySettings = { onOpen(CourseScheduleDisplaySettingsRoute) },
            onQuickAddCourse = { scheduleId, day, startSection, endSection, week ->
                onOpen(QuickAddCustomCourseRoute(scheduleId, day, startSection, endSection, week))
            },
            onManageCourse = { scheduleId, courseId ->
                if (courseId != null) onOpen(CustomCourseDetailRoute(scheduleId, courseId))
                else onOpen(CourseScheduleManageRoute(scheduleId))
            },
            onSelectOccurrence = model::selectOccurrence,
        )
    }
    entry<CourseScheduleSettingsRoute> {
        val model = viewModel { CustomCourseScheduleViewModel(repository) }
        val state by model.state.collectAsStateWithLifecycle()
        CourseScheduleSettingsScreen(
            state = state,
            onBack = onBack,
            onManage = { onOpen(CourseScheduleManageRoute(it)) },
            onActivate = model::activate,
            onDelete = model::deleteSchedule,
            onCreate = model::create,
            onClearMessage = model::clearMessage,
            onClearFieldError = model::clearFieldError,
        )
    }
    entry<CourseScheduleDisplaySettingsRoute> {
        val model = viewModel { CourseScheduleDisplaySettingsViewModel(repository) }
        val state by model.state.collectAsStateWithLifecycle()
        CourseScheduleDisplaySettingsScreen(
            state = state,
            onBack = onBack,
            onUpdate = model::update,
            onReset = model::reset,
            onClearError = model::clearError,
        )
    }
    entry<CourseScheduleManageRoute> { route ->
        val model = viewModel { CustomCourseScheduleViewModel(repository) }
        val state by model.state.collectAsStateWithLifecycle()
        val schedule = state.schedules.firstOrNull { it.id == route.scheduleId }
        CourseScheduleManageScreen(
            schedule = schedule,
            courses = schedule?.let(model::coursesFor).orEmpty(),
            state = state,
            onBack = popRoute(route),
            onCourse = { onOpen(CustomCourseDetailRoute(route.scheduleId, it)) },
            onActivate = { model.activate(route.scheduleId) },
            onDeleteSchedule = { model.deleteSchedule(route.scheduleId, it) },
            onDeleteCourse = { model.deleteCourse(route.scheduleId, it) {} },
            onSaveInfo = { info, saved -> model.saveSchedule(route.scheduleId, info, saved) },
            onAddCourse = { name, teacher, group, saved -> model.saveCourse(route.scheduleId, null, name, teacher, group, saved) },
            onClearMessage = model::clearMessage,
            onClearFieldError = model::clearFieldError,
        )
    }
    entry<CustomCourseDetailRoute> { route ->
        val model = viewModel { CustomCourseScheduleViewModel(repository) }
        val state by model.state.collectAsStateWithLifecycle()
        val schedule = state.schedules.firstOrNull { it.id == route.scheduleId }
        val course = schedule?.courses?.firstOrNull { it.id == route.courseId }
        CustomCourseDetailScreen(
            course = course,
            sessions = course?.let(model::sessionsFor).orEmpty(),
            weekCount = schedule?.weekCount ?: schoolWeekCount(),
            sectionCount = model.sectionCount,
            state = state,
            onBack = popRoute(route),
            onSaveCourse = { name, teacher, group, saved ->
                model.saveCourse(route.scheduleId, route.courseId, name, teacher, group, saved)
            },
            onDeleteCourse = { model.deleteCourse(route.scheduleId, route.courseId, it) },
            onSaveSession = { id, session, saved ->
                model.saveSession(route.scheduleId, route.courseId, id, session, saved)
            },
            onDeleteSession = { model.deleteSession(route.scheduleId, route.courseId, it) },
            onClearMessage = model::clearMessage,
            onClearFieldError = model::clearFieldError,
        )
    }
    entry<QuickAddCustomCourseRoute> { route ->
        val model = viewModel { CustomCourseScheduleViewModel(repository) }
        val state by model.state.collectAsStateWithLifecycle()
        val schedule = state.schedules.firstOrNull { it.id == route.scheduleId }
        QuickAddCustomCourseScreen(
            schedule = schedule,
            initialDay = route.day,
            initialStartSection = route.startSection,
            initialEndSection = route.endSection,
            initialWeek = route.week,
            weekCount = schedule?.weekCount ?: schoolWeekCount(),
            sectionCount = model.sectionCount,
            state = state,
            onBack = popRoute(route),
            onSubmit = { name, teacher, group, session, onSuccess ->
                model.addCourseWithSession(route.scheduleId, name, teacher, group, session, onSuccess)
            },
            onClearMessage = model::clearMessage,
            onClearFieldError = model::clearFieldError,
        )
    }
}
