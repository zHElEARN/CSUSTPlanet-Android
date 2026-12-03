package com.zhelearn.csustplanet.ui.features.schedule

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zhelearn.csustplanet.data.schedule.ScheduleEventRepository

@Composable
internal fun ScheduleRoute(
    repository: ScheduleEventRepository,
    modifier: Modifier = Modifier,
) {
    val model = viewModel { ScheduleViewModel(repository) }
    val state by model.state.collectAsStateWithLifecycle()
    ScheduleScreen(
        state = state,
        onToggleKind = model::toggleKind,
        onShowEnded = model::setShowsEnded,
        onRestoreFilter = model::restoreFilter,
        onLoadCustomEvent = model::loadCustomEvent,
        onSaveCustomEvent = model::saveCustomEvent,
        onDeleteCustomEvent = model::deleteCustomEvent,
        onClearEditorMessage = model::clearEditorMessage,
        onClearTitleError = model::clearTitleError,
        onClearTimeError = model::clearTimeError,
        onResetEditorErrors = model::resetEditorErrors,
        modifier = modifier,
    )
}
