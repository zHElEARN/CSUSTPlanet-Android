package com.zhelearn.csustplanet.ui.features.schedule

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.schedule.CustomScheduleEvent
import com.zhelearn.csustplanet.data.schedule.CustomScheduleEventException
import com.zhelearn.csustplanet.data.schedule.CustomScheduleEventIssue
import com.zhelearn.csustplanet.data.schedule.ScheduleEvent
import com.zhelearn.csustplanet.data.schedule.ScheduleEventKind
import com.zhelearn.csustplanet.data.schedule.ScheduleEventRepository
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

internal data class CustomEventEditorState(
    val busy: Boolean = false,
    @param:StringRes val message: Int? = null,
    @param:StringRes val titleError: Int? = null,
    @param:StringRes val timeError: Int? = null,
)

internal data class ScheduleUiState(
    val now: Instant = Instant.now(),
    val selectedKinds: Set<ScheduleEventKind> = ScheduleEventKind.entries.toSet(),
    val showsEnded: Boolean = true,
    val events: List<ScheduleEvent> = emptyList(),
    val timeline: ScheduleTimeline? = null,
    val editor: CustomEventEditorState = CustomEventEditorState(),
)

private data class ScheduleFilter(
    val kinds: Set<ScheduleEventKind> = ScheduleEventKind.entries.toSet(),
    val showsEnded: Boolean = true,
)

internal class ScheduleViewModel(private val repository: ScheduleEventRepository) : ViewModel() {
    private val filter = MutableStateFlow(ScheduleFilter())
    private val editor = MutableStateFlow(CustomEventEditorState())
    private val clock = flow {
        while (true) {
            val now = Instant.now()
            emit(now)
            delay((60_000L - Math.floorMod(now.toEpochMilli(), 60_000L)).milliseconds)
        }
    }

    val state = combine(repository.events, clock, filter, editor) { events, now, filter, editor ->
        ScheduleUiState(
            now = now,
            selectedKinds = filter.kinds,
            showsEnded = filter.showsEnded,
            events = events,
            timeline = scheduleTimeline(events, filter.kinds, filter.showsEnded, now),
            editor = editor,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScheduleUiState())

    fun toggleKind(kind: ScheduleEventKind) = filter.update { current ->
        current.copy(kinds = if (kind in current.kinds) current.kinds - kind else current.kinds + kind)
    }

    fun setShowsEnded(showsEnded: Boolean) = filter.update { it.copy(showsEnded = showsEnded) }

    fun restoreFilter() { filter.value = ScheduleFilter() }

    fun clearEditorMessage() = editor.update { it.copy(message = null) }

    fun clearTitleError() = editor.update { it.copy(titleError = null) }

    fun clearTimeError() = editor.update { it.copy(timeError = null) }

    fun resetEditorErrors() {
        editor.update { it.copy(message = null, titleError = null, timeError = null) }
    }

    fun loadCustomEvent(id: String, onLoaded: (CustomScheduleEvent) -> Unit) {
        var loaded: CustomScheduleEvent? = null
        performCustomAction(
            fallback = R.string.schedule_custom_load_failed,
            onSuccess = { loaded?.let(onLoaded) },
        ) {
            loaded = repository.customEvents.fetch(id)
        }
    }

    fun saveCustomEvent(
        id: String?,
        title: String,
        day: LocalDate,
        startTime: LocalTime,
        endTime: LocalTime,
        location: String?,
        notes: String?,
        onSuccess: () -> Unit,
    ) = performCustomAction(
        fallback = R.string.schedule_custom_save_failed,
        onSuccess = onSuccess,
    ) {
        repository.customEvents.save(id, title, day, startTime, endTime, location, notes)
    }

    fun deleteCustomEvent(id: String, onSuccess: () -> Unit) = performCustomAction(
        fallback = R.string.schedule_custom_delete_failed,
        onSuccess = onSuccess,
    ) {
        repository.customEvents.delete(id)
    }

    private fun performCustomAction(
        @StringRes fallback: Int,
        onSuccess: () -> Unit,
        operation: suspend () -> Unit,
    ) {
        if (editor.value.busy) return
        editor.value = CustomEventEditorState(busy = true)
        viewModelScope.launch {
            try {
                operation()
            } catch (error: CancellationException) {
                throw error
            } catch (error: CustomScheduleEventException) {
                editor.update {
                    when (error.issue) {
                        CustomScheduleEventIssue.EmptyTitle -> it.copy(titleError = R.string.schedule_custom_empty_title)
                        CustomScheduleEventIssue.InvalidTimeRange -> it.copy(timeError = R.string.schedule_custom_invalid_time)
                        CustomScheduleEventIssue.NotFound -> it.copy(message = R.string.schedule_custom_not_found)
                    }
                }
                return@launch
            } catch (_: Exception) {
                editor.update { it.copy(message = fallback) }
                return@launch
            } finally {
                editor.update { it.copy(busy = false) }
            }
            onSuccess()
        }
    }
}
