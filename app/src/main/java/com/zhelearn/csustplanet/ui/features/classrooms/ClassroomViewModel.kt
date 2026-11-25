package com.zhelearn.csustplanet.ui.features.classrooms

import android.icu.text.Collator
import android.icu.text.RuleBasedCollator
import android.icu.text.StringSearch
import java.text.StringCharacterIterator
import java.util.Locale
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustkit.Campus
import com.zhelearn.csustplanet.data.classrooms.ClassroomRepository
import com.zhelearn.csustplanet.data.schedule.schoolZone
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class ClassroomState(
    val snapshot: ClassroomSnapshot? = null,
    val loading: Boolean = false,
    val updatedAt: Long? = null,
    val error: String? = null,
    val week: Int = 1,
    val day: Int = LocalDate.now(schoolZone).dayOfWeek.value % 7,
    val start: Int = 1,
    val end: Int = 2,
    val search: String = "",
    val showOccupied: Boolean = false,
) {
    val sectionCount get() = snapshot?.sectionCount ?: sectionTimes.size
    val weekCount get() = snapshot?.weekCount ?: defaultWeekCount
    val selection get() = minOf(start, end)..maxOf(start, end)
    val rooms get() = snapshot?.rooms(week, day).orEmpty()
    val visibleRooms get(): List<ClassroomAvailability> {
        val query = search.trim()
        val collator = (Collator.getInstance(Locale.getDefault()) as RuleBasedCollator).apply { strength = Collator.SECONDARY }
        return rooms.filter {
            (showOccupied || it.isAvailable(selection)) && (query.isEmpty() ||
                (it.id.isNotEmpty() && StringSearch(query, StringCharacterIterator(it.id), collator).first() != StringSearch.DONE))
        }
    }
}
internal class ClassroomViewModel(private val repository: ClassroomRepository) : ViewModel() {
    private val mutable = MutableStateFlow(ClassroomState())
    val state = mutable.asStateFlow()
    private val cacheLoad = viewModelScope.launch {
        repository.cached()?.let { sessions -> mutable.update { it.copy(snapshot = ClassroomSnapshot(sessions)) } }
    }
    fun query(campus: Campus) {
        if (mutable.value.loading) return
        mutable.update { it.copy(loading = true) }
        viewModelScope.launch {
            try {
                cacheLoad.join()
                val snapshot = ClassroomSnapshot(repository.query(campus))
                mutable.update { it.copy(snapshot = snapshot, updatedAt = System.currentTimeMillis(),
                    start = minOf(it.start, snapshot.sectionCount), end = minOf(it.end, snapshot.sectionCount)) }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.update { it.copy(error = e.localizedMessage ?: e.toString()) } }
            finally { mutable.update { it.copy(loading = false) } }
        }
    }
    fun setWeek(value: Int) = mutable.update { it.copy(week = value) }
    fun setDay(value: Int) = mutable.update { it.copy(day = value) }
    fun setStart(value: Int) = mutable.update { it.copy(start = value, end = maxOf(value, it.end)) }
    fun setEnd(value: Int) = mutable.update { it.copy(end = value, start = minOf(value, it.start)) }
    fun setSearch(value: String) = mutable.update { it.copy(search = value) }
    fun setShowOccupied(value: Boolean) = mutable.update { it.copy(showOccupied = value) }
    fun clearError() = mutable.update { it.copy(error = null) }
}
