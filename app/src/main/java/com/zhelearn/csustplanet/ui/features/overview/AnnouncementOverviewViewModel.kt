package com.zhelearn.csustplanet.ui.features.overview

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

internal data class AnnouncementOverviewState(
    val announcements: List<Announcement>? = null,
    val readIds: Set<String> = emptySet(),
    val loading: Boolean = false,
    val error: ErrorMessage? = null,
) {
    val unreadCount: Int get() = announcements.orEmpty().count { it.id !in readIds }
}

internal class AnnouncementOverviewViewModel(private val repository: AnnouncementRepository) : ViewModel() {
    private val mutable = MutableStateFlow(AnnouncementOverviewState())
    val state = mutable.asStateFlow()

    init {
        viewModelScope.launch {
            combine(repository.announcements, repository.readIds) { announcements, ids -> announcements to ids }
                .collect { (announcements, ids) -> mutable.update { it.copy(announcements = announcements, readIds = ids) } }
        }
        mutable.update { it.copy(loading = true) }
        viewModelScope.launch {
            try { repository.loadInitial() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* Initial overview loading is silent, as on iOS. */ }
            finally { mutable.update { it.copy(loading = false) } }
        }
    }

    fun markAllRead() {
        val ids = mutable.value.announcements.orEmpty().map { it.id }.toSet()
        viewModelScope.launch {
            try { repository.markRead(ids) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.update { it.copy(error = e.toErrorMessage(R.string.announcement_read_error)) } }
        }
    }

    fun clearError() = mutable.update { it.copy(error = null) }
}
