package com.zhelearn.csustplanet.ui.features.schedule

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.data.schedule.CourseScheduleRepository
import com.zhelearn.csustplanet.data.schedule.schoolWeekCount
import kotlinx.serialization.Serializable

@Serializable internal data object CourseScheduleRoute : NavKey
@Serializable internal data object CourseScheduleSettingsRoute : NavKey
@Serializable internal data class CourseScheduleManageRoute(val scheduleId: String) : NavKey
@Serializable internal data class CustomCourseDetailRoute(val scheduleId: String, val courseId: String) : NavKey

internal fun EntryProviderScope<NavKey>.courseScheduleEntries(
    repository: CourseScheduleRepository,
    onBack: () -> Unit,
    onOpen: (NavKey) -> Unit,
) {
    entry<CourseScheduleRoute> {
        val model = viewModel { CourseScheduleViewModel(repository) }
        val state by model.state.collectAsStateWithLifecycle()
        CourseScheduleScreen(
            state, onBack, { model.refresh() }, model::openSemesters, model::loadSemesters, model::chooseSemester,
            { model.refresh(state.semesterChoice) }, model::week, model::clearError,
            onOpenSettings = { onOpen(CourseScheduleSettingsRoute) },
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
    entry<CourseScheduleManageRoute> { route ->
        val model = viewModel { CustomCourseScheduleViewModel(repository) }
        val state by model.state.collectAsStateWithLifecycle()
        val schedule = state.schedules.firstOrNull { it.id == route.scheduleId }
        CourseScheduleManageScreen(
            schedule = schedule,
            courses = schedule?.let(model::coursesFor).orEmpty(),
            state = state,
            onBack = onBack,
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
            onBack = onBack,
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
}
