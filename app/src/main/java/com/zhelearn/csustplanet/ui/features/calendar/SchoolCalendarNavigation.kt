package com.zhelearn.csustplanet.ui.features.calendar

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.data.calendar.SchoolCalendarRepository
import kotlinx.serialization.Serializable

@Serializable internal data object SchoolCalendarRoute : NavKey
@Serializable private data class CalendarDetailRoute(val semester: String) : NavKey

internal fun EntryProviderScope<NavKey>.schoolCalendarEntries(repository: SchoolCalendarRepository, backStack: MutableList<NavKey>, onBack: () -> Unit) {
    entry<SchoolCalendarRoute> {
        val model = viewModel { CalendarListViewModel(repository) }
        val state by model.state.collectAsStateWithLifecycle()
        SchoolCalendarListScreen(state, onBack, model::refresh, model::clearError) {
            backStack.add(CalendarDetailRoute(it))
        }
    }
    entry<CalendarDetailRoute> { route ->
        val model = viewModel { CalendarDetailViewModel(repository, route.semester) }
        val state by model.state.collectAsStateWithLifecycle()
        SchoolCalendarDetailScreen(route.semester, state, onBack, model::clearError)
    }
}
