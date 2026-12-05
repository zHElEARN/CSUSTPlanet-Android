package com.zhelearn.csustplanet.widget.schedule

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.zhelearn.csustplanet.data.alarm.AlarmScheduler
import com.zhelearn.csustplanet.data.alarm.AlarmTask
import com.zhelearn.csustplanet.data.schedule.CourseScheduleRepository
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val TAG = "TodayCoursesWidget"
private val EARLY_REFERENCE_WINDOW: Duration = Duration.ofSeconds(5)

internal data class WidgetRenderTrigger(
    val revision: Long = 0L,
    val referenceTime: Instant = Instant.EPOCH,
) {
    fun resolveNow(actualNow: Instant = Instant.now()): Instant {
        if (!referenceTime.isAfter(actualNow)) return actualNow
        val ahead = Duration.between(actualNow, referenceTime)
        return if (ahead <= EARLY_REFERENCE_WINDOW) referenceTime else actualNow
    }
}

@OptIn(FlowPreview::class)
internal class TodayCoursesWidgetCoordinator(
    context: Context,
    private val courseScheduleRepository: CourseScheduleRepository,
    private val alarmScheduler: AlarmScheduler,
) : AlarmTask, DefaultLifecycleObserver {
    private val appContext = context.applicationContext
    private val widgetProvider = ComponentName(appContext, TodayCoursesWidgetReceiver::class.java)
    override val id: String = "today_courses_widget"
    override val requiresExactAlarm: Boolean = false

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val syncMutex = Mutex()
    private val _renderTrigger = MutableStateFlow(WidgetRenderTrigger())
    val renderTrigger: StateFlow<WidgetRenderTrigger> = _renderTrigger.asStateFlow()

    private var scheduleObserveJob: Job? = null
    private var started = false

    @Synchronized
    fun start() {
        if (started) return
        alarmScheduler.register(this)
        started = true
        scope.launch(Dispatchers.Main.immediate) {
            ProcessLifecycleOwner.get().lifecycle.addObserver(this@TodayCoursesWidgetCoordinator)
        }
        scope.launch {
            syncPresenceAndSchedule(refreshWidgets = false)
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        scope.launch {
            syncPresenceAndSchedule(refreshWidgets = true)
        }
    }

    fun onWidgetsEnabledOrUpdated() {
        scope.launch {
            syncPresenceAndSchedule(refreshWidgets = false)
        }
    }

    fun onAllWidgetsDisabled() {
        scope.launch {
            try {
                syncMutex.withLock {
                    stopObservingSchedule()
                }
                alarmScheduler.reschedule()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Failed to clear today courses widget schedule on disable", error)
            }
        }
    }

    override suspend fun nextTriggerTime(now: Instant): Instant? {
        if (!hasPlacedWidgets()) {
            stopObservingSchedule()
            return null
        }
        startObservingSchedule()
        val activeSchedule = courseScheduleRepository.activeCourseSchedule.first()
        return TodayCoursesWidgetPlan.nextTriggerTime(activeSchedule, now)
    }

    override suspend fun onAlarm(now: Instant) {
        syncMutex.withLock {
            if (!hasPlacedWidgets()) {
                stopObservingSchedule()
                return
            }
            startObservingSchedule()
            refreshWidgetsLocked(now)
        }
    }

    override suspend fun onResync(now: Instant) {
        syncMutex.withLock {
            if (!hasPlacedWidgets()) {
                stopObservingSchedule()
                return
            }
            startObservingSchedule()
            refreshWidgetsLocked(now)
        }
    }

    private suspend fun syncPresenceAndSchedule(
        now: Instant = Instant.now(),
        refreshWidgets: Boolean = false,
    ) {
        try {
            syncMutex.withLock {
                if (hasPlacedWidgets()) {
                    startObservingSchedule()
                    if (refreshWidgets) {
                        refreshWidgetsLocked(now)
                    }
                } else {
                    stopObservingSchedule()
                }
            }
            alarmScheduler.reschedule(now = now)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Failed to sync today courses widget state", error)
        }
    }

    private suspend fun onCourseScheduleUpdated() {
        try {
            val now = Instant.now()
            syncMutex.withLock {
                if (!hasPlacedWidgets()) {
                    stopObservingSchedule()
                    return@withLock
                }
                refreshWidgetsLocked(now)
            }
            alarmScheduler.reschedule(now = now)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Failed to refresh today courses widgets after schedule update", error)
        }
    }

    private suspend fun refreshWidgetsLocked(referenceTime: Instant) {
        _renderTrigger.value = WidgetRenderTrigger(
            revision = _renderTrigger.value.revision + 1L,
            referenceTime = referenceTime,
        )
        try {
            TodayCoursesWidget.updateAll(appContext)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Could not update today courses widgets", error)
        }
    }

    private fun hasPlacedWidgets(): Boolean = try {
        AppWidgetManager.getInstance(appContext).getAppWidgetIds(widgetProvider).isNotEmpty()
    } catch (error: Exception) {
        Log.w(TAG, "Could not query today courses widget ids", error)
        false
    }

    @Synchronized
    private fun startObservingSchedule() {
        if (scheduleObserveJob != null) return
        scheduleObserveJob = scope.launch {
            courseScheduleRepository.activeCourseSchedule
                .distinctUntilChanged()
                .drop(1)
                .debounce(300)
                .collect {
                    onCourseScheduleUpdated()
                }
        }
    }

    @Synchronized
    private fun stopObservingSchedule() {
        scheduleObserveJob?.cancel()
        scheduleObserveJob = null
    }
}
