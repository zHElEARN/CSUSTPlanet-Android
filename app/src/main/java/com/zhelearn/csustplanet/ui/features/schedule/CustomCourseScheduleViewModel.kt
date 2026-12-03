package com.zhelearn.csustplanet.ui.features.schedule

import android.icu.text.Collator
import android.icu.text.RuleBasedCollator
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.schedule.CourseScheduleRepository
import com.zhelearn.csustplanet.data.schedule.CourseScheduleSettings
import com.zhelearn.csustplanet.data.schedule.CustomCourse
import com.zhelearn.csustplanet.data.schedule.CustomCourseSchedule
import com.zhelearn.csustplanet.data.schedule.CustomScheduleException
import com.zhelearn.csustplanet.data.schedule.CustomScheduleInfo
import com.zhelearn.csustplanet.data.schedule.CustomScheduleIssue
import com.zhelearn.csustplanet.data.schedule.CustomSession
import com.zhelearn.csustplanet.data.schedule.ScheduleSession
import com.zhelearn.csustplanet.data.schedule.schoolSectionTimes
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class CustomCourseScheduleState(
    val settings: CourseScheduleSettings? = null,
    val saving: Boolean = false,
    @param:StringRes val message: Int? = null,
    @param:StringRes val fieldError: Int? = null,
) {
    val schedules: List<CustomCourseSchedule> get() = settings?.custom.orEmpty()
}

internal class CustomCourseScheduleViewModel(private val repository: CourseScheduleRepository) : ViewModel() {
    private val mutable = MutableStateFlow(CustomCourseScheduleState())
    val state = mutable.asStateFlow()
    private val store = repository.customSchedules
    private val nameOrder = (Collator.getInstance() as RuleBasedCollator).apply { setNumericCollation(true) }
    val sectionCount = schoolSectionTimes().size

    init {
        viewModelScope.launch {
            repository.settings.collect { settings ->
                val sorted = settings.custom.sortedWith(compareBy(nameOrder) { it.name })
                mutable.update { current ->
                    val readError = R.string.custom_schedule_read_failed.takeIf {
                        settings.customReadFailed && current.settings?.customReadFailed != true
                    }
                    current.copy(settings = settings.copy(custom = sorted), message = readError ?: current.message)
                }
            }
        }
    }

    fun coursesFor(schedule: CustomCourseSchedule): List<CustomCourse> =
        schedule.courses.sortedWith(compareBy(nameOrder) { it.name })

    fun sessionsFor(course: CustomCourse): List<CustomSession> =
        course.sessions.sortedWith(compareBy({ it.value.day % 7 }, { it.value.start }))

    fun create(name: String, defaultName: String, date: LocalDate?, onSuccess: () -> Unit) {
        val title = name.trim().ifEmpty { defaultName }
        perform(if (date == null) R.string.custom_schedule_import_failed else R.string.custom_schedule_create_failed, onSuccess) {
            if (date == null) repository.importSchoolSchedule(title)
            else store.create(title, date)
        }
    }

    fun activate(id: String?) = perform(R.string.custom_schedule_activate_failed) { repository.activateSchedule(id) }

    fun deleteSchedule(id: String, onSuccess: () -> Unit) =
        perform(R.string.custom_schedule_delete_failed, onSuccess) { repository.deleteCustomSchedule(id) }

    fun saveSchedule(id: String, info: CustomScheduleInfo, onSuccess: () -> Unit) =
        perform(R.string.custom_schedule_save_failed, onSuccess) { store.updateSchedule(id, info) }

    fun saveCourse(scheduleId: String, courseId: String?, name: String, teacher: String, group: String, onSuccess: () -> Unit) =
        perform(
            fallback = if (courseId == null) R.string.custom_schedule_add_failed else R.string.custom_schedule_save_failed,
            onSuccess = onSuccess,
            blankNameError = R.string.custom_schedule_blank_course,
        ) {
            store.saveCourse(scheduleId, courseId, name, teacher, group)
        }

    fun addCourseWithSession(
        scheduleId: String,
        name: String,
        teacher: String,
        group: String,
        session: ScheduleSession,
        onSuccess: () -> Unit,
    ) = perform(
        fallback = R.string.custom_schedule_add_failed,
        onSuccess = onSuccess,
        blankNameError = R.string.custom_schedule_blank_course,
    ) {
        store.addCourseWithSession(scheduleId, name, teacher, group, session)
    }

    fun deleteCourse(scheduleId: String, courseId: String, onSuccess: () -> Unit) =
        perform(R.string.custom_schedule_delete_failed, onSuccess) { store.deleteCourse(scheduleId, courseId) }

    fun saveSession(scheduleId: String, courseId: String, sessionId: String?, session: ScheduleSession, onSuccess: () -> Unit) =
        perform(if (sessionId == null) R.string.custom_schedule_add_failed else R.string.custom_schedule_save_failed, onSuccess) {
            store.saveSession(scheduleId, courseId, sessionId, session)
        }

    fun deleteSession(scheduleId: String, courseId: String, sessionId: String) =
        perform(R.string.custom_schedule_delete_failed) { store.deleteSession(scheduleId, courseId, sessionId) }

    fun clearMessage() = mutable.update { it.copy(message = null) }
    fun clearFieldError() = mutable.update { it.copy(fieldError = null) }

    private fun perform(
        @StringRes fallback: Int,
        onSuccess: () -> Unit = {},
        @StringRes blankNameError: Int = R.string.custom_schedule_blank_name,
        operation: suspend () -> Unit,
    ) {
        if (mutable.value.saving) return
        mutable.update { it.copy(saving = true, message = null, fieldError = null) }
        viewModelScope.launch {
            try {
                operation()
            } catch (error: CancellationException) {
                throw error
            } catch (error: CustomScheduleException) {
                mutable.update {
                    when (error.issue) {
                        CustomScheduleIssue.BlankName -> it.copy(fieldError = blankNameError)
                        CustomScheduleIssue.NotSunday -> it.copy(fieldError = R.string.custom_schedule_sunday_required)
                        CustomScheduleIssue.SectionRange -> it.copy(fieldError = R.string.custom_schedule_section_order)
                        CustomScheduleIssue.EmptyWeeks -> it.copy(fieldError = R.string.custom_schedule_empty_weeks)
                        CustomScheduleIssue.DuplicateCourse -> it.copy(message = R.string.custom_schedule_duplicate_course)
                        CustomScheduleIssue.DuplicateSession -> it.copy(message = R.string.custom_schedule_duplicate_session)
                        CustomScheduleIssue.NoSchool -> it.copy(message = R.string.custom_schedule_no_school)
                        CustomScheduleIssue.Active -> it.copy(message = R.string.custom_schedule_active_delete_error)
                        CustomScheduleIssue.Missing -> it.copy(message = R.string.custom_schedule_missing)
                    }
                }
                return@launch
            } catch (_: Exception) {
                mutable.update { it.copy(message = fallback) }
                return@launch
            } finally {
                mutable.update { it.copy(saving = false) }
            }
            onSuccess()
        }
    }
}
