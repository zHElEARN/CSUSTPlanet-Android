package com.zhelearn.csustplanet.data.notification

import android.content.Context
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.zhelearn.csustplanet.data.alarm.AlarmScheduler
import com.zhelearn.csustplanet.data.alarm.AlarmTask
import com.zhelearn.csustplanet.data.schedule.CourseScheduleRepository
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val TAG = "CourseLiveUpdates"

internal data class CourseLiveUpdateUiSnapshot(
    val isEnabled: Boolean = false,
    val permissions: NotificationPermissionState = NotificationPermissionState(
        notificationGranted = false,
        exactAlarmGranted = false,
        promotedNotificationGranted = true,
    ),
)

internal enum class EnableCourseLiveUpdateResult {
    Success,
    SuccessWithoutPromoted,
    NeedNotificationPermission,
    NeedExactAlarmPermission,
}

@OptIn(FlowPreview::class)
internal class CourseLiveUpdateCoordinator(
    context: Context,
    private val courseScheduleRepository: CourseScheduleRepository,
    private val alarmScheduler: AlarmScheduler,
) : AlarmTask, DefaultLifecycleObserver {
    private val appContext = context.applicationContext
    override val id: String = "course_live_updates"
    private val store = CourseLiveUpdateStore(appContext)
    private val sender = CourseLiveUpdateSender(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val syncMutex = Mutex()

    private val permissionsState = MutableStateFlow(NotificationPermissionHelper.currentState(appContext))
    private var scheduleObserveJob: Job? = null
    private var started = false

    val state: StateFlow<CourseLiveUpdateUiSnapshot> = combine(
        store.isEnabled,
        permissionsState,
    ) { enabled, permissions ->
        CourseLiveUpdateUiSnapshot(
            isEnabled = enabled,
            permissions = permissions,
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = CourseLiveUpdateUiSnapshot(permissions = permissionsState.value),
    )

    @Synchronized
    fun start() {
        if (started) return
        alarmScheduler.register(this)
        sender.ensureChannel()
        started = true

        scope.launch(Dispatchers.Main.immediate) {
            ProcessLifecycleOwner.get().lifecycle.addObserver(this@CourseLiveUpdateCoordinator)
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        refreshPermissions()
    }

    fun refreshPermissions() {
        scope.launch {
            val now = Instant.now()
            val shouldReschedule = syncMutex.withLock {
                val permissions = NotificationPermissionHelper.currentState(appContext)
                permissionsState.value = permissions
                val enabled = store.readEnabled()
                if (!enabled) {
                    stopObservingSchedule()
                    sender.cancel()
                    return@withLock false
                }

                if (!permissions.allLiveUpdatePermissionsGranted) {
                    store.setEnabled(false)
                    stopObservingSchedule()
                    sender.cancel()
                    return@withLock true
                }

                startObservingSchedule()
                syncCurrentNotificationLocked(now = now, allowAlert = false)
                true
            }
            if (shouldReschedule) {
                alarmScheduler.reschedule(now = now)
            }
        }
    }

    suspend fun setEnabledByUser(enabled: Boolean): EnableCourseLiveUpdateResult {
        val now = Instant.now()
        val result = syncMutex.withLock {
            val currentEnabled = store.readEnabled()
            val permissions = NotificationPermissionHelper.currentState(appContext)
            permissionsState.value = permissions

            if (!enabled) {
                if (currentEnabled) {
                    store.setEnabled(false)
                    stopObservingSchedule()
                }
                sender.cancel()
                return@withLock EnableCourseLiveUpdateResult.Success
            }

            if (!permissions.notificationGranted) {
                return@withLock EnableCourseLiveUpdateResult.NeedNotificationPermission
            }
            if (!permissions.exactAlarmGranted) {
                return@withLock EnableCourseLiveUpdateResult.NeedExactAlarmPermission
            }

            store.setEnabled(true)
            startObservingSchedule()
            syncCurrentNotificationLocked(now = now, allowAlert = false)
            if (permissions.promotedNotificationGranted) {
                EnableCourseLiveUpdateResult.Success
            } else {
                EnableCourseLiveUpdateResult.SuccessWithoutPromoted
            }
        }

        if (result == EnableCourseLiveUpdateResult.Success ||
            result == EnableCourseLiveUpdateResult.SuccessWithoutPromoted
        ) {
            alarmScheduler.reschedule(now = now)
        }
        return result
    }

    override suspend fun nextTriggerTime(now: Instant): Instant? {
        if (!store.readEnabled()) return null

        val permissions = NotificationPermissionHelper.currentState(appContext)
        permissionsState.value = permissions
        if (!permissions.allLiveUpdatePermissionsGranted) {
            store.setEnabled(false)
            stopObservingSchedule()
            sender.cancel()
            return null
        }

        val activeSchedule = courseScheduleRepository.activeCourseSchedule.first()
        val occurrences = CourseLiveUpdatePlan.collectOccurrences(activeSchedule)
        return CourseLiveUpdatePlan.nextTriggerTime(occurrences, now)
    }

    override suspend fun onAlarm(now: Instant) {
        syncMutex.withLock {
            if (!store.readEnabled()) {
                sender.cancel()
                return
            }

            val permissions = NotificationPermissionHelper.currentState(appContext)
            permissionsState.value = permissions
            if (!permissions.allLiveUpdatePermissionsGranted) {
                store.setEnabled(false)
                stopObservingSchedule()
                sender.cancel()
                return
            }

            syncCurrentNotificationLocked(now = now, allowAlert = true)
        }
    }

    override suspend fun onResync(now: Instant) {
        syncMutex.withLock {
            val permissions = NotificationPermissionHelper.currentState(appContext)
            permissionsState.value = permissions
            if (!store.readEnabled()) {
                sender.cancel()
                return
            }

            if (!permissions.allLiveUpdatePermissionsGranted) {
                store.setEnabled(false)
                stopObservingSchedule()
                sender.cancel()
                return
            }

            syncCurrentNotificationLocked(now = now, allowAlert = false)
        }
    }

    private suspend fun onCourseScheduleUpdated() {
        try {
            val now = Instant.now()
            val shouldReschedule = syncMutex.withLock {
                if (!store.readEnabled()) return@withLock false
                val permissions = NotificationPermissionHelper.currentState(appContext)
                permissionsState.value = permissions
                if (!permissions.allLiveUpdatePermissionsGranted) {
                    store.setEnabled(false)
                    stopObservingSchedule()
                    sender.cancel()
                    return@withLock true
                }
                syncCurrentNotificationLocked(now = now, allowAlert = false)
                true
            }
            if (shouldReschedule) {
                alarmScheduler.reschedule(now = now)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Failed to update course live update after schedule change", error)
        }
    }

    private suspend fun syncCurrentNotificationLocked(now: Instant, allowAlert: Boolean) {
        val activeSchedule = courseScheduleRepository.activeCourseSchedule.first()
        val occurrences = CourseLiveUpdatePlan.collectOccurrences(activeSchedule)
        val liveState = CourseLiveUpdatePlan.resolveState(occurrences, now)
        if (liveState == null) {
            sender.cancel()
            return
        }

        val isNewCourseUpcoming = allowAlert &&
            liveState.phase == CourseLiveUpdatePhase.Upcoming &&
            sender.activeSessionKey() != liveState.occurrence.sessionKey
        sender.show(state = liveState, now = now, silent = !isNewCourseUpcoming)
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
