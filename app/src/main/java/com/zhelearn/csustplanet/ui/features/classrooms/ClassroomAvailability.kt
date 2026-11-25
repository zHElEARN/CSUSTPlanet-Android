package com.zhelearn.csustplanet.ui.features.classrooms

import android.icu.text.Collator
import android.icu.text.RuleBasedCollator
import com.zhelearn.csustkit.defaultWeekCount
import com.zhelearn.csustkit.sectionTimes
import com.zhelearn.csustplanet.data.classrooms.ClassroomSession
import java.util.Locale

internal val weekdays = listOf(1, 2, 3, 4, 5, 6, 0)
internal fun dayName(day: Int) = listOf("星期日", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六")[day]
internal val sectionTimes by lazy { sectionTimes() }
internal val defaultWeekCount by lazy { defaultWeekCount().toInt() }

internal class ClassroomSnapshot(sessions: List<ClassroomSession>) {
    private val groups = sessions.groupBy { it.classroom }
    private val collator = (Collator.getInstance(Locale.getDefault()) as RuleBasedCollator).apply { numericCollation = true }
    private val names = groups.keys.sortedWith { a, b -> collator.compare(a, b) }
    val sectionCount = maxOf(sectionTimes.size, sessions.maxOfOrNull { it.end } ?: 0)
    val weekCount = maxOf(defaultWeekCount, sessions.flatMap { it.weeks }.maxOrNull() ?: 0)
    fun rooms(week: Int, day: Int) = names.map { ClassroomAvailability(it, groups.getValue(it), week, day, sectionCount) }
}

internal data class ClassroomAvailability(val id: String, val allSessions: List<ClassroomSession>, val week: Int, val day: Int, val sectionCount: Int) {
    val sessions = allSessions.filter { week in it.weeks && it.day == day }.sortedWith(sessionOrder)
    val occupied = sessions.flatMap { (it.start..it.end).toList() }.toSet()
    val freeRanges: List<IntRange> = run {
        val occupied = occupied
        val result = mutableListOf<IntRange>()
        var start: Int? = null
        for (section in 1..sectionCount + 1) {
            if (section <= sectionCount && section !in occupied) { if (start == null) start = section }
            else if (start != null) { result += start..(section - 1); start = null }
        }
        result
    }
    val freeCount = (1..sectionCount).count { it !in occupied }
    fun isAvailable(range: IntRange) = range.none { it in occupied }
    fun freeRange(range: IntRange) = freeRanges.firstOrNull { it.first <= range.first && it.last >= range.last }
    fun on(week: Int, day: Int) = copy(week = week, day = day)
}
internal val sessionOrder = compareBy<ClassroomSession>({ it.start }, { it.end }, { it.courseLabel })
internal fun sectionLabel(range: IntRange) = if (range.first == range.last) "第 ${range.first} 节" else "第 ${range.first}–${range.last} 节"
internal fun timeLabel(range: IntRange): String? = if (range.first >= 1 && range.last <= sectionTimes.size)
    "${sectionTimes[range.first - 1].start}–${sectionTimes[range.last - 1].end}" else null
internal fun weeksLabel(weeks: List<Int>): String {
    val sorted = weeks.distinct().sorted()
    val parts = mutableListOf<String>()
    var index = 0
    while (index < sorted.size) {
        val start = sorted[index++]
        var end = start
        while (index < sorted.size && sorted[index] == end + 1) end = sorted[index++]
        parts += if (start == end) "$start" else "$start–$end"
    }
    return "第 ${parts.joinToString("、")} 周"
}
