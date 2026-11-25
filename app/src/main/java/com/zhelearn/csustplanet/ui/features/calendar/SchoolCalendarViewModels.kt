package com.zhelearn.csustplanet.ui.features.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustplanet.data.calendar.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class CalendarListState(val calendars: List<SchoolCalendar> = emptyList(), val loading: Boolean = false, val error: String? = null)
internal class CalendarListViewModel(private val repository: SchoolCalendarRepository) : ViewModel() {
    private val mutable = MutableStateFlow(CalendarListState())
    val state = mutable.asStateFlow()
    init { refresh() }
    fun refresh() {
        if (mutable.value.loading) return
        mutable.update { it.copy(loading = true) }
        viewModelScope.launch {
            try { val result = repository.calendars().sortedByDescending { it.semesterCode }; mutable.update { it.copy(calendars = result) } }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.update { it.copy(error = e.localizedMessage ?: e.toString()) } }
            finally { mutable.update { it.copy(loading = false) } }
        }
    }
    fun clearError() = mutable.update { it.copy(error = null) }
}

internal data class CalendarWeek(val days: List<LocalDate>, val number: Long?)
internal data class CalendarSpan(val text: String, val rows: Int, val custom: Boolean = false)
internal data class CalendarTable(val weeks: List<CalendarWeek>, val weekSpans: List<CalendarSpan>, val monthSpans: List<CalendarSpan>, val notes: List<String>)
internal data class CalendarDetailState(val config: SemesterCalendarConfig? = null, val table: CalendarTable? = null, val loading: Boolean = false, val error: String? = null)

internal class CalendarDetailViewModel(repository: SchoolCalendarRepository, semester: String) : ViewModel() {
    private val mutable = MutableStateFlow(CalendarDetailState(loading = true))
    val state = mutable.asStateFlow()
    init {
        viewModelScope.launch {
            try {
                val config = repository.calendar(semester)
                val table = generateCalendar(config)
                mutable.update { it.copy(config = config, table = table) }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.update { it.copy(error = e.localizedMessage ?: e.toString()) } }
            finally { mutable.update { it.copy(loading = false) } }
        }
    }
    fun clearError() = mutable.update { it.copy(error = null) }
}

private fun generateCalendar(config: SemesterCalendarConfig): CalendarTable? {
    val zone = ZoneId.systemDefault()
    fun date(value: String) = Instant.parse(value).atZone(zone).toLocalDate()
    val dates = try { listOf(date(config.calendarStart), date(config.calendarEnd), date(config.semesterStart), date(config.semesterEnd)) }
        catch (_: java.time.DateTimeException) { return null }
    val (start, end, semesterStart, semesterEnd) = dates
    val semesterSunday = semesterStart.minusDays((semesterStart.dayOfWeek.value % 7).toLong())
    val semesterSaturday = semesterEnd.plusDays((6 - semesterEnd.dayOfWeek.value % 7).toLong())
    val weeks = mutableListOf<CalendarWeek>()
    var current = start
    while (current <= end) {
        val sunday = current
        val number = if (sunday.plusDays(6) >= semesterSunday && sunday <= semesterSaturday)
            ChronoUnit.DAYS.between(semesterSunday, sunday) / 7 + 1 else null
        weeks += CalendarWeek((0..6).map { sunday.plusDays(it.toLong()) }, number)
        current = sunday.plusDays(7)
    }
    val weekSpans = mutableListOf<CalendarSpan>()
    var row = 1
    while (row <= weeks.size) {
        val custom = config.customWeekRanges.firstOrNull { it.startRow == row }
        if (custom != null) {
            weekSpans += CalendarSpan(custom.content, custom.endRow - custom.startRow + 1, true)
            row = custom.endRow + 1
        } else {
            weekSpans += CalendarSpan(weeks[row - 1].number?.toString().orEmpty(), 1)
            row++
        }
    }
    val months = listOf("一月", "二月", "三月", "四月", "五月", "六月", "七月", "八月", "九月", "十月", "十一月", "十二月")
    val monthSpans = mutableListOf<CalendarSpan>()
    weeks.forEach { week ->
        val name = months[week.days.first().monthValue - 1]
        if (monthSpans.lastOrNull()?.text == name) {
            val last = monthSpans.removeAt(monthSpans.lastIndex)
            monthSpans += last.copy(rows = last.rows + 1)
        } else monthSpans += CalendarSpan(name, 1)
    }
    val notes = MutableList(weeks.size) { "" }
    val circleNumbers = listOf("①", "②", "③", "④", "⑤", "⑥", "⑦", "⑧", "⑨", "⑩")
    var sequence = 1
    config.notes.forEach { note ->
        val index = note.row - 1
        if (index in notes.indices) {
            val prefix = if (note.needNumber == true) {
                val number = circleNumbers.getOrNull(sequence - 1) ?: sequence.toString()
                sequence++
                "$number "
            } else ""
            notes[index] = prefix + note.content
        }
    }
    return CalendarTable(weeks, weekSpans, monthSpans, notes)
}
