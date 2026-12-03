package com.zhelearn.csustplanet.ui.features.classrooms

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.data.classrooms.ClassroomRepository
import com.zhelearn.csustplanet.data.schedule.CourseScheduleRepository
import kotlinx.serialization.Serializable

@Serializable internal data object ClassroomRoute : NavKey

internal fun EntryProviderScope<NavKey>.classroomEntry(
    repository: ClassroomRepository,
    courseScheduleRepository: CourseScheduleRepository,
    onBack: () -> Unit,
) {
    entry<ClassroomRoute> {
        val model = viewModel { ClassroomViewModel(repository, courseScheduleRepository) }
        val state by model.state.collectAsStateWithLifecycle()
        ClassroomScreen(state, onBack, model::query, model::setWeek, model::setDay, model::setStart,
            model::setEnd, model::setSearch, model::setShowOccupied, model::clearError)
    }
}
