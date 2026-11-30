package com.zhelearn.csustplanet.ui.features.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustplanet.data.schedule.ScheduleEventKind
import com.zhelearn.csustplanet.data.schedule.ScheduleEventRepository
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlin.time.Duration.Companion.milliseconds

internal data class ScheduleUiState(
    val now: Instant = Instant.now(),
    val selectedKinds: Set<ScheduleEventKind> = ScheduleEventKind.entries.toSet(),
    val showsEnded: Boolean = true,
    val timeline: ScheduleTimeline? = null,
)

private data class ScheduleFilter(
    val kinds: Set<ScheduleEventKind> = ScheduleEventKind.entries.toSet(),
    val showsEnded: Boolean = true,
)

internal class ScheduleViewModel(repository: ScheduleEventRepository) : ViewModel() {
    private val filter = MutableStateFlow(ScheduleFilter())
    private val clock = flow {
        while (true) {
            val now = Instant.now()
            emit(now)
            delay((60_000L - Math.floorMod(now.toEpochMilli(), 60_000L)).milliseconds)
        }
    }

    val state = combine(repository.events, clock, filter) { events, now, filter ->
        ScheduleUiState(
            now = now,
            selectedKinds = filter.kinds,
            showsEnded = filter.showsEnded,
            timeline = scheduleTimeline(events, filter.kinds, filter.showsEnded, now),
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScheduleUiState())

    fun toggleKind(kind: ScheduleEventKind) = filter.update { current ->
        current.copy(kinds = if (kind in current.kinds) current.kinds - kind else current.kinds + kind)
    }

    fun setShowsEnded(showsEnded: Boolean) = filter.update { it.copy(showsEnded = showsEnded) }

    fun restoreFilter() { filter.value = ScheduleFilter() }
}
