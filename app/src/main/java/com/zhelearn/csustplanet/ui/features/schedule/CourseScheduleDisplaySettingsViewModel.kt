package com.zhelearn.csustplanet.ui.features.schedule

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustplanet.data.schedule.CourseScheduleData
import com.zhelearn.csustplanet.data.schedule.CourseScheduleDisplaySettings
import com.zhelearn.csustplanet.data.schedule.CourseScheduleRepository
import com.zhelearn.csustplanet.data.schedule.ScheduledOccurrence
import com.zhelearn.csustplanet.data.schedule.calculateSchedule
import com.zhelearn.csustplanet.data.schedule.schoolSectionTimes
import com.zhelearn.csustplanet.data.schedule.schoolZone
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class PreviewCourseCard(
    val courseName: String,
    val classroom: String?,
    val teacher: String?,
    val color: Color,
)

internal sealed interface PreviewDayColumn {
    data class Double(val card: PreviewCourseCard) : PreviewDayColumn
    data class Split(
        val first: PreviewCourseCard?,
        val second: PreviewCourseCard?,
    ) : PreviewDayColumn
}

internal data class CourseSchedulePreviewData(
    val firstSection: Int,
    /** Key: 0 = 周日, 1 = 周一 ... 6 = 周六 */
    val columns: Map<Int, PreviewDayColumn>,
) {
    val sections: List<Int>
        get() = listOf(firstSection, firstSection + 1)

    companion object {
        fun fromSchedule(schedule: CourseScheduleData, sectionCount: Int): CourseSchedulePreviewData? {
            if (sectionCount < 2) return null
            val calculations = calculateSchedule(schedule, LocalDate.now(schoolZone))
            val weekly = calculations.coursesByWeek
            val currentWeek = calculations.currentWeek
            val occurrences = when {
                currentWeek != null && !weekly[currentWeek].isNullOrEmpty() -> weekly.getValue(currentWeek)
                else -> weekly.entries
                    .filter { it.value.isNotEmpty() }
                    .maxWithOrNull(compareBy<Map.Entry<Int, List<ScheduledOccurrence>>> { it.value.size }.thenByDescending { it.key })
                    ?.value
                    ?: return null
            }

            val colors = courseColors(schedule.courses)
            fun makeCard(occurrence: ScheduledOccurrence) = PreviewCourseCard(
                courseName = occurrence.course.name,
                classroom = occurrence.session.classroom,
                teacher = occurrence.course.teacher,
                color = colors[occurrence.course.name] ?: Color.Gray,
            )

            var bestData: CourseSchedulePreviewData? = null
            var bestCount = 0
            for (first in 1 until sectionCount step 2) {
                val second = first + 1
                val columns = mutableMapOf<Int, PreviewDayColumn>()
                var cardCount = 0

                for (dayColumn in 0..6) {
                    val dayItems = occurrences.filter {
                        it.session.day % 7 == dayColumn &&
                            it.session.start >= first &&
                            it.session.end <= second
                    }
                    val spanTwo = dayItems.firstOrNull { it.session.start == first && it.session.end == second }
                    if (spanTwo != null) {
                        columns[dayColumn] = PreviewDayColumn.Double(makeCard(spanTwo))
                        cardCount += 1
                    } else {
                        val firstCard = dayItems.firstOrNull { it.session.start == first }?.let(::makeCard)
                        val secondCard = dayItems.firstOrNull { it.session.start == second }?.let(::makeCard)
                        if (firstCard != null || secondCard != null) {
                            columns[dayColumn] = PreviewDayColumn.Split(firstCard, secondCard)
                            cardCount += (if (firstCard != null) 1 else 0) + (if (secondCard != null) 1 else 0)
                        }
                    }
                }

                if (cardCount > bestCount) {
                    bestCount = cardCount
                    bestData = CourseSchedulePreviewData(firstSection = first, columns = columns)
                }
            }
            return bestData
        }

        fun fallback(): CourseSchedulePreviewData = CourseSchedulePreviewData(
            firstSection = 1,
            columns = mapOf(
                1 to PreviewDayColumn.Double(
                    PreviewCourseCard("数据结构与算法", "云综A-204", "张伟教授", coursePaletteColor(6)),
                ),
                2 to PreviewDayColumn.Double(
                    PreviewCourseCard("Java EE框架技术", "金12-205", "徐聪讲师", coursePaletteColor(0)),
                ),
                3 to PreviewDayColumn.Double(
                    PreviewCourseCard("高等数学(上)", "理B-301", "王芳副教授", coursePaletteColor(4)),
                ),
                4 to PreviewDayColumn.Double(
                    PreviewCourseCard("计算机组成原理", "金6-409", "李明讲师", coursePaletteColor(2)),
                ),
                5 to PreviewDayColumn.Split(
                    first = PreviewCourseCard("形势与政策", "云综B-102", "赵敏讲师", coursePaletteColor(1)),
                    second = null,
                ),
            ),
        )
    }
}

internal data class CourseScheduleDisplaySettingsUiState(
    val settings: CourseScheduleDisplaySettings = CourseScheduleDisplaySettings.Default,
    val ready: Boolean = false,
    val preview: CourseSchedulePreviewData = CourseSchedulePreviewData.fallback(),
    val saveFailed: Boolean = false,
)

internal class CourseScheduleDisplaySettingsViewModel(
    private val repository: CourseScheduleRepository,
) : ViewModel() {
    private val mutable = MutableStateFlow(CourseScheduleDisplaySettingsUiState())
    val state = mutable.asStateFlow()

    private val saveRequests = MutableSharedFlow<CourseScheduleDisplaySettings>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private var pendingSave: CourseScheduleDisplaySettings? = null

    init {
        viewModelScope.launch {
            val initialSettings = repository.displaySettings.settings.first()
            val activeSchedule = repository.activeCourseSchedule.first()
            val preview = activeSchedule.data
                ?.let { CourseSchedulePreviewData.fromSchedule(it, schoolSectionTimes().size) }
                ?: CourseSchedulePreviewData.fallback()
            mutable.update {
                it.copy(settings = initialSettings, preview = preview, ready = true)
            }
        }
        viewModelScope.launch {
            try {
                saveRequests.collect { latest ->
                    persist(latest, reportError = true)
                }
            } finally {
                pendingSave?.let { remaining ->
                    persist(remaining, reportError = false)
                }
            }
        }
    }

    private suspend fun persist(value: CourseScheduleDisplaySettings, reportError: Boolean) {
        try {
            withContext(NonCancellable) {
                repository.displaySettings.update(value)
                if (pendingSave == value) pendingSave = null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (reportError) mutable.update { it.copy(saveFailed = true) }
        }
    }

    fun update(transform: (CourseScheduleDisplaySettings) -> CourseScheduleDisplaySettings) {
        val current = mutable.value.settings
        val next = transform(current)
        if (next == current) return
        pendingSave = next
        mutable.update { it.copy(settings = next, saveFailed = false) }
        saveRequests.tryEmit(next)
    }

    fun reset() = update { CourseScheduleDisplaySettings.Default }

    fun clearError() {
        mutable.update { it.copy(saveFailed = false) }
    }
}
