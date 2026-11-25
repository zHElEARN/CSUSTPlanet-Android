package com.zhelearn.csustplanet.ui.features.schedule

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.data.schedule.CourseScheduleRepository
import kotlinx.serialization.Serializable

@Serializable internal data object CourseScheduleRoute : NavKey
internal fun EntryProviderScope<NavKey>.courseScheduleEntry(repository: CourseScheduleRepository, onBack: () -> Unit) {
    entry<CourseScheduleRoute> {
        val model = viewModel { CourseScheduleViewModel(repository) }
        val state by model.state.collectAsStateWithLifecycle()
        CourseScheduleScreen(state, onBack, { model.refresh() }, model::openSemesters, model::loadSemesters, model::chooseSemester,
            { model.refresh(state.semesterChoice) }, model::week, model::clearError)
    }
}
