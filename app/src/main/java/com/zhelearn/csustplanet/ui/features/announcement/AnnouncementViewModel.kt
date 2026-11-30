package com.zhelearn.csustplanet.ui.features.announcement

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.announcement.Announcement
import com.zhelearn.csustplanet.data.announcement.AnnouncementRepository
import com.zhelearn.csustplanet.ui.components.ErrorMessage
import com.zhelearn.csustplanet.ui.components.toErrorMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class AnnouncementListState(
    val announcements: List<Announcement>? = null,
    val readIds: Set<String> = emptySet(),
    val loading: Boolean = true,
    val error: ErrorMessage? = null,
) {
    val sorted: List<Announcement> get() = announcements.orEmpty().sortedWith(
        compareByDescending<Announcement> { it.isBanner }.thenByDescending { it.createdAtMillis }.thenByDescending { it.id }
    )
}

internal class AnnouncementListViewModel(private val repository: AnnouncementRepository) : ViewModel() {
    private val mutable = MutableStateFlow(AnnouncementListState())
    val state = mutable.asStateFlow()
    private var markedOnEntry = false

    init {
        viewModelScope.launch {
            combine(repository.announcements, repository.readIds) { announcements, ids -> announcements to ids }
                .collect { (announcements, ids) ->
                    mutable.update { it.copy(announcements = announcements, readIds = ids) }
                    if (announcements != null && !markedOnEntry) {
                        markedOnEntry = true
                        try { repository.markRead(announcements.map { it.id }.toSet()) }
                        catch (e: CancellationException) { throw e }
                        catch (e: Exception) { mutable.update { it.copy(error = e.toErrorMessage(R.string.announcement_read_error)) } }
                    }
                }
        }
        viewModelScope.launch {
            try {
                repository.loadInitial()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.update { it.copy(error = e.toErrorMessage(R.string.announcement_query_error)) } }
            finally { mutable.update { it.copy(loading = false) } }
        }
    }

    fun refresh() {
        if (mutable.value.loading) return
        mutable.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try { repository.refresh() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.update { it.copy(error = e.toErrorMessage(R.string.announcement_query_error)) } }
            finally { mutable.update { it.copy(loading = false) } }
        }
    }

    fun clearError() = mutable.update { it.copy(error = null) }
}
