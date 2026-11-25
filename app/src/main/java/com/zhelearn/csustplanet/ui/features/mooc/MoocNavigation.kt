package com.zhelearn.csustplanet.ui.features.mooc

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustkit.ConnectionMode
import com.zhelearn.csustplanet.data.auth.AuthRepository
import com.zhelearn.csustplanet.data.mooc.CourseRecord
import com.zhelearn.csustplanet.data.mooc.MoocRepository
import kotlinx.serialization.Serializable
import kotlinx.coroutines.flow.map

@Serializable internal data object CoursesRoute : NavKey
@Serializable internal data object AssignmentsRoute : NavKey
@Serializable private data class CourseDetailRoute(val course: CourseRecord) : NavKey
@Serializable private data class CoursePageRoute(val id: String) : NavKey

internal fun EntryProviderScope<NavKey>.moocEntries(repository: MoocRepository, auth: AuthRepository, mode: ConnectionMode, backStack: MutableList<NavKey>, onBack: () -> Unit) {
    entry<CoursesRoute> {
        val model = viewModel { MoocViewModel(load = repository::courses) }
        val state by model.state.collectAsStateWithLifecycle()
        CoursesScreen(state, onBack, model::refresh, model::clearError, model::setSearchText) { backStack.add(CourseDetailRoute(it)) }
    }
    entry<AssignmentsRoute> {
        val model = viewModel { MoocViewModel(load = repository::refreshGroups, cached = repository.cachedGroups.map { it?.value }) }
        val state by model.state.collectAsStateWithLifecycle()
        AssignmentsScreen(state, onBack, model::refresh, model::clearError) { backStack.add(CoursePageRoute(it)) }
    }
    entry<CourseDetailRoute> { route ->
        val model = viewModel { MoocViewModel(load = { repository.assignments(route.course) }) }
        val state by model.state.collectAsStateWithLifecycle()
        CourseDetailScreen(route.course, state, onBack, model::refresh, model::clearError) { backStack.add(CoursePageRoute(route.course.id)) }
    }
    entry<CoursePageRoute> { route -> CoursePageScreen(route.id, mode, auth::exportCookies, onBack) }
}
