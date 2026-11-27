package com.zhelearn.csustplanet.ui.features.schedule

import com.zhelearn.csustplanet.data.schedule.ScheduleEvent
import com.zhelearn.csustplanet.data.schedule.ScheduleEventKind
import com.zhelearn.csustplanet.data.schedule.schoolZone
import java.time.Instant
import java.time.LocalDate

internal sealed interface ScheduleSection {
    val key: String
    fun contains(date: LocalDate): Boolean

    data class Day(val date: LocalDate, val events: List<ScheduleEvent>) : ScheduleSection {
        override val key = "day:$date"
        override fun contains(date: LocalDate) = this.date == date
    }

    data class Empty(val start: LocalDate, val end: LocalDate) : ScheduleSection {
        override val key = "empty:$start:$end"
        override fun contains(date: LocalDate) = date in start..end
    }
}

internal sealed interface ScheduleIndicator {
    data class BeforeEvent(val id: String) : ScheduleIndicator
    data class AfterDay(val date: LocalDate) : ScheduleIndicator
    data class InEmptySection(val key: String) : ScheduleIndicator
}

internal data class ScheduleTimeline(
    val sections: List<ScheduleSection>,
    val eventDates: Set<LocalDate>,
    val indicator: ScheduleIndicator?,
) {
    fun targetIndex(date: LocalDate): Int? {
        val containing = sections.indexOfFirst { it.contains(date) }
        if (containing >= 0) return containing
        val days = sections.withIndex().filter { it.value is ScheduleSection.Day }
        if (days.isEmpty()) return null
        return if (date < (days.first().value as ScheduleSection.Day).date) days.first().index else days.last().index
    }
}

internal fun ScheduleSection.activeDate(today: LocalDate): LocalDate = when (this) {
    is ScheduleSection.Day -> date
    is ScheduleSection.Empty -> if (contains(today)) today else start
}

internal fun scheduleTimeline(
    events: List<ScheduleEvent>,
    kinds: Set<ScheduleEventKind>,
    showsEnded: Boolean,
    now: Instant,
): ScheduleTimeline {
    val sorted = events.filter { it.kind in kinds && (showsEnded || !it.isEnded(now)) }
        .sortedWith(compareBy<ScheduleEvent> { it.start }.thenBy { it.kind.ordinal }.thenBy { it.id })
    val grouped = sorted.groupBy { it.start.atZone(schoolZone).toLocalDate() }.toSortedMap()
    val today = now.atZone(schoolZone).toLocalDate()
    val sections = buildList {
        val days = grouped.keys.toList()
        if (days.isEmpty()) {
            add(ScheduleSection.Empty(today, today))
        } else {
            if (today < days.first()) add(ScheduleSection.Empty(today, days.first().minusDays(1)))
            days.forEachIndexed { index, day ->
                add(ScheduleSection.Day(day, grouped.getValue(day)))
                val next = days.getOrNull(index + 1)
                if (next != null && day.plusDays(1) < next) {
                    add(ScheduleSection.Empty(day.plusDays(1), next.minusDays(1)))
                }
            }
            if (days.last() < today) add(ScheduleSection.Empty(days.last().plusDays(1), today))
        }
    }
    val ongoing = sorted.firstOrNull { it.end != null && it.start <= now && now < it.end }
    val todayEvents = grouped[today].orEmpty()
    val nextToday = todayEvents.firstOrNull { it.start >= now }
    val indicator = when {
        ongoing != null -> ScheduleIndicator.BeforeEvent(ongoing.id)
        nextToday != null -> ScheduleIndicator.BeforeEvent(nextToday.id)
        todayEvents.isNotEmpty() -> ScheduleIndicator.AfterDay(today)
        else -> sections.filterIsInstance<ScheduleSection.Empty>().firstOrNull { it.contains(today) }
            ?.let { ScheduleIndicator.InEmptySection(it.key) }
    }
    return ScheduleTimeline(sections, grouped.keys, indicator)
}
