package com.zhelearn.csustplanet.ui.features.classrooms

import android.icu.text.Collator
import android.icu.text.RuleBasedCollator
import android.icu.text.StringSearch
import java.text.StringCharacterIterator
import java.util.Locale
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustkit.Campus
import com.zhelearn.csustkit.SemesterStatus
import com.zhelearn.csustkit.semesterStatus
import com.zhelearn.csustplanet.data.classrooms.ClassroomRepository
import com.zhelearn.csustplanet.data.schedule.CourseScheduleRepository
import com.zhelearn.csustplanet.data.schedule.schoolSectionTimes
import com.zhelearn.csustplanet.data.schedule.schoolWeekCount
import com.zhelearn.csustplanet.data.schedule.schoolZone
import com.zhelearn.csustplanet.data.schedule.toCalendarDate
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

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
internal class ClassroomViewModel(
    private val repository: ClassroomRepository,
    private val courseScheduleRepository: CourseScheduleRepository,
) : ViewModel() {
    private val mutable = MutableStateFlow(ClassroomState())
    val state = mutable.asStateFlow()
    init {
        viewModelScope.launch {
            repository.cachedSchedule.collect { cached ->
                val snapshot = cached?.value?.let(::ClassroomSnapshot)
                mutable.update { state -> state.copy(snapshot = snapshot, updatedAt = cached?.cachedAt,
                    start = snapshot?.let { minOf(state.start, it.sectionCount) } ?: state.start,
                    end = snapshot?.let { minOf(state.end, it.sectionCount) } ?: state.end) }
            }
        }
        viewModelScope.launch {
            val today = LocalDate.now(schoolZone)
            val startDate = courseScheduleRepository.activeCourseSchedule.first().data?.startDate
            val week = startDate?.let { date ->
                val status = semesterStatus(LocalDate.parse(date).toCalendarDate(), today.toCalendarDate(), schoolWeekCount().toLong())
                (status as? SemesterStatus.InSemester)?.week?.toInt()
            }
            if (week == null) {
                mutable.update { it.copy(week = 1, day = 1, start = 1, end = 2) }
                return@launch
            }
            val minuteOfDay = LocalTime.now(schoolZone).let { it.hour * 60 + it.minute }
            val sections = schoolSectionTimes()
            val pairs = sections.indices.chunked(2)
            val pair = pairs.firstOrNull { sectionsInPair ->
                val end = LocalTime.parse(sections[sectionsInPair.last()].end)
                end.hour * 60 + end.minute > minuteOfDay
            } ?: pairs.last()
            mutable.update {
                it.copy(week = week, day = today.dayOfWeek.value % 7, start = pair.first() + 1, end = pair.last() + 1)
            }
        }
    }
    fun query(campus: Campus) {
        if (mutable.value.loading) return
        mutable.update { it.copy(loading = true) }
        viewModelScope.launch {
            try {
                repository.query(campus)
            } catch (e: CancellationException) { throw e }
            catch (e: IOException) { mutable.update { it.copy(error = e.localizedMessage ?: e.toString()) } }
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
