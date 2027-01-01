package com.zhelearn.csustplanet.ui.features.physics

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustkit.PhysicsExperimentException
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.cache.Cached
import com.zhelearn.csustplanet.data.auth.SessionStorageException
import com.zhelearn.csustplanet.data.calendar.SystemCalendarException
import com.zhelearn.csustplanet.data.calendar.SystemCalendarExporter
import com.zhelearn.csustplanet.data.calendar.errorMessageRes
import com.zhelearn.csustplanet.data.physics.*
import com.zhelearn.csustplanet.ui.components.ErrorMessage
import com.zhelearn.csustplanet.ui.components.relativeDateText
import com.zhelearn.csustplanet.ui.components.toErrorMessage
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class PhysicsScheduleState(
    val cache: Cached<List<PhysicsCourse>>? = null,
    val loading: Boolean = false,
    val isExportingCalendar: Boolean = false,
    val message: String? = null,
    val calendarError: ErrorMessage? = null,
    @param:StringRes val noticeRes: Int? = null,
)
internal class PhysicsScheduleViewModel(
    private val repository: PhysicsRepository,
    private val calendarExporter: SystemCalendarExporter,
) : ViewModel() {
    private val mutable = MutableStateFlow(PhysicsScheduleState())
    val state = mutable.asStateFlow()
    private val ready = CompletableDeferred<Unit>()
    init {
        viewModelScope.launch {
            try { repository.cachedSchedule.collect { value -> mutable.update { it.copy(cache = value) }; ready.complete(Unit) } }
            finally { ready.complete(Unit) }
        }
        viewModelScope.launch { repository.loginClosed.collect { refresh() } }
        refresh()
    }
    fun refresh() {
        if (mutable.value.loading) return
        mutable.update { it.copy(loading = true) }
        viewModelScope.launch {
            try { ready.await(); repository.refreshSchedule() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                val cache = mutable.value.cache
                val error = physicsError(e)
                val message = if (cache == null) error else {
                    val age = relativeDateText(Instant.ofEpochMilli(cache.cachedAt), Instant.now(), java.util.Locale.getDefault())
                    if (e is PhysicsExperimentException.NotLoggedIn) "未登录大物实验，\n已加载上次查询数据（$age）"
                    else "错误：$error，\n已加载上次查询数据（$age）"
                }
                mutable.update { it.copy(message = message) }
            } finally { mutable.update { it.copy(loading = false) } }
        }
    }
    fun exportToCalendar() {
        val current = mutable.value
        if (current.loading || current.isExportingCalendar) return
        val courses = current.cache?.value.orEmpty().filter { it.end >= it.start }
        if (courses.isEmpty()) {
            mutable.update { it.copy(calendarError = ErrorMessage(null, R.string.physics_calendar_no_events)) }
            return
        }
        mutable.update { it.copy(isExportingCalendar = true, calendarError = null) }
        viewModelScope.launch {
            try {
                calendarExporter.exportPhysicsSchedule(courses)
                mutable.update { it.copy(noticeRes = R.string.physics_calendar_export_success) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: SystemCalendarException) {
                mutable.update { it.copy(calendarError = ErrorMessage(null, error.issue.errorMessageRes())) }
            } catch (error: Exception) {
                mutable.update { it.copy(calendarError = error.toErrorMessage(R.string.course_schedule_calendar_export_failed)) }
            } finally {
                mutable.update { it.copy(isExportingCalendar = false) }
            }
        }
    }
    fun clearMessage() = mutable.update { it.copy(message = null) }
    fun clearCalendarError() = mutable.update { it.copy(calendarError = null) }
    fun clearNotice() = mutable.update { it.copy(noticeRes = null) }
}
internal data class PhysicsGradesState(val grades: List<PhysicsGrade>? = null, val loading: Boolean = false, val message: String? = null)
internal class PhysicsGradesViewModel(private val repository: PhysicsRepository) : ViewModel() {
    private val mutable = MutableStateFlow(PhysicsGradesState())
    val state = mutable.asStateFlow()
    init {
        viewModelScope.launch { repository.loginClosed.collect { refresh() } }
        refresh()
    }
    fun refresh() {
        if (mutable.value.loading) return
        mutable.update { it.copy(loading = true) }
        viewModelScope.launch {
            try { val grades = repository.grades(); mutable.update { it.copy(grades = grades) } }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.update { it.copy(message = physicsError(e)) } }
            finally { mutable.update { it.copy(loading = false) } }
        }
    }
    fun clearMessage() = mutable.update { it.copy(message = null) }
}
internal data class PhysicsLoginState(val username: String = "", val password: String = "", val loading: Boolean = true, val message: String? = null, val completed: Boolean = false)
internal class PhysicsLoginViewModel(private val repository: PhysicsRepository) : ViewModel() {
    private val mutable = MutableStateFlow(PhysicsLoginState())
    val state = mutable.asStateFlow()
    init { viewModelScope.launch {
        try { repository.savedCredentials()?.let { saved -> mutable.update { it.copy(username = saved.username, password = saved.password) } } }
        catch (e: SessionStorageException) { mutable.update { it.copy(message = physicsError(e)) } }
        finally { mutable.update { it.copy(loading = false) } }
    } }
    fun username(value: String) = mutable.update { it.copy(username = value) }
    fun password(value: String) = mutable.update { it.copy(password = value) }
    fun login() {
        val current = mutable.value
        if (current.loading || current.username.isEmpty() || current.password.isEmpty()) return
        mutable.update { it.copy(loading = true) }
        viewModelScope.launch {
            try { repository.login(current.username, current.password); mutable.update { it.copy(completed = true) } }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.update { it.copy(message = physicsError(e)) } }
            finally { mutable.update { it.copy(loading = false) } }
        }
    }
    fun clearMessage() = mutable.update { it.copy(message = null) }
}
private fun physicsError(error: Exception): String = when (error) {
    is SessionStorageException -> "无法读取或保存本机登录凭据，请重试。"
    else -> error.localizedMessage ?: error.toString()
}
