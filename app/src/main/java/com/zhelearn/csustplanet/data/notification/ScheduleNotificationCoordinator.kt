package com.zhelearn.csustplanet.data.notification

import android.content.Context
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.zhelearn.csustplanet.data.alarm.AlarmScheduler
import com.zhelearn.csustplanet.data.alarm.AlarmTask
import com.zhelearn.csustplanet.data.schedule.ScheduleEventKind
import com.zhelearn.csustplanet.data.schedule.ScheduleEventRepository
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

private const val TAG = "ScheduleNotifications"

internal data class ScheduleNotificationUiSnapshot(
    val isEnabled: Boolean = false,
    val customRules: Map<ScheduleEventKind, ScheduleNotificationRule> = emptyMap(),
    val notificationPermissionRequested: Boolean = false,
    val permissions: NotificationPermissionState = NotificationPermissionState(
        notificationGranted = false,
        exactAlarmGranted = false,
    ),
) {
    fun rule(kind: ScheduleEventKind): ScheduleNotificationRule =
        customRules[kind] ?: ScheduleNotificationRule.defaults(kind)

    val hasCustomRules: Boolean
        get() = ScheduleEventKind.entries.any { rule(it) != ScheduleNotificationRule.defaults(it) }
}

internal enum class EnableScheduleNotificationResult {
    Success,
    NeedNotificationPermission,
    NeedExactAlarmPermission,
}

@OptIn(FlowPreview::class)
internal class ScheduleNotificationCoordinator(
    context: Context,
    private val scheduleEventRepository: ScheduleEventRepository,
    private val alarmScheduler: AlarmScheduler,
) : AlarmTask, DefaultLifecycleObserver {
    private val appContext = context.applicationContext
    override val id: String = "schedule_notifications"
    private val store = ScheduleNotificationStore(appContext)
    private val sender = ScheduleNotificationSender(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val permissionsState = MutableStateFlow(NotificationPermissionHelper.currentState(appContext))
    private var scheduleObserveJob: Job? = null
    private var started = false

    val state: StateFlow<ScheduleNotificationUiSnapshot> = combine(
        store.preferences,
        permissionsState,
    ) { prefs, permissions ->
        ScheduleNotificationUiSnapshot(
            isEnabled = prefs.isEnabled,
            customRules = prefs.customRules,
            notificationPermissionRequested = prefs.notificationPermissionRequested,
            permissions = permissions,
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = ScheduleNotificationUiSnapshot(permissions = permissionsState.value),
    )

    @Synchronized
    fun start() {
        if (started) return
        alarmScheduler.register(this)
        sender.ensureChannel()
        started = true

        scope.launch(Dispatchers.Main.immediate) {
            ProcessLifecycleOwner.get().lifecycle.addObserver(this@ScheduleNotificationCoordinator)
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        refreshPermissions()
    }

    fun refreshPermissions() {
        scope.launch {
            val permissions = NotificationPermissionHelper.currentState(appContext)
            permissionsState.value = permissions
            val prefs = store.read()
            if (!prefs.isEnabled) {
                stopObservingSchedule()
                return@launch
            }

            if (!permissions.allSchedulePermissionsGranted) {
                store.setEnabled(false)
                stopObservingSchedule()
            } else {
                startObservingSchedule()
            }
            alarmScheduler.reschedule()
        }
    }

    fun markNotificationPermissionRequested() {
        scope.launch {
            store.markNotificationPermissionRequested()
        }
    }

    suspend fun setEnabledByUser(enabled: Boolean): EnableScheduleNotificationResult {
        val current = store.read()
        val permissions = NotificationPermissionHelper.currentState(appContext)
        permissionsState.value = permissions

        if (!enabled) {
            if (current.isEnabled) {
                store.setEnabled(false)
                stopObservingSchedule()
                alarmScheduler.reschedule()
            }
            return EnableScheduleNotificationResult.Success
        }

        if (!permissions.notificationGranted) {
            return EnableScheduleNotificationResult.NeedNotificationPermission
        }
        if (!permissions.exactAlarmGranted) {
            return EnableScheduleNotificationResult.NeedExactAlarmPermission
        }

        val now = Instant.now()
        store.setEnabled(enabled = true, watermark = now)
        startObservingSchedule()
        alarmScheduler.reschedule(now = now)
        return EnableScheduleNotificationResult.Success
    }

    fun setRule(kind: ScheduleEventKind, rule: ScheduleNotificationRule) {
        scope.launch {
            val normalized = rule.copy(leadTime = rule.leadTime.clamped(ScheduleNotificationRule.maxLeadTime))
            val current = store.read()
            if (current.rule(kind) == normalized) return@launch
            val now = Instant.now()
            store.setRule(kind = kind, rule = normalized, watermark = if (current.isEnabled) now else null)
            if (current.isEnabled) {
                alarmScheduler.reschedule(now = now)
            }
        }
    }

    fun resetRules() {
        scope.launch {
            val current = store.read()
            if (!current.hasCustomRules) return@launch
            val now = Instant.now()
            store.resetRules(watermark = if (current.isEnabled) now else null)
            if (current.isEnabled) {
                alarmScheduler.reschedule(now = now)
            }
        }
    }

    suspend fun onScheduleDataUpdated() {
        try {
            val prefs = store.read()
            if (!prefs.isEnabled) return
            val now = Instant.now()
            store.setWatermark(now)
            alarmScheduler.reschedule(now = now)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Failed to reschedule after schedule data update", error)
        }
    }

    override suspend fun nextTriggerTime(now: Instant): Instant? {
        val prefs = store.read()
        if (!prefs.isEnabled) return null

        val permissions = NotificationPermissionHelper.currentState(appContext)
        permissionsState.value = permissions
        if (!permissions.allSchedulePermissionsGranted) {
            store.setEnabled(false)
            return null
        }

        val events = scheduleEventRepository.events.first()
        val watermark = Instant.ofEpochMilli(prefs.watermarkMillis)
        return ScheduleNotificationPlan.nextTriggerTime(
            events = events,
            rules = prefs.customRules,
            watermark = watermark,
            now = now,
        )
    }

    override suspend fun onAlarm(now: Instant) {
        val prefs = store.read()
        if (!prefs.isEnabled) return

        val permissions = NotificationPermissionHelper.currentState(appContext)
        permissionsState.value = permissions
        if (!permissions.allSchedulePermissionsGranted) {
            store.setEnabled(false)
            return
        }

        val events = scheduleEventRepository.events.first()
        val watermark = Instant.ofEpochMilli(prefs.watermarkMillis)
        val dueDrafts = ScheduleNotificationPlan.dueDrafts(
            events = events,
            rules = prefs.customRules,
            watermark = watermark,
            now = now,
            deliveredKeys = prefs.deliveredKeys,
        )
        if (dueDrafts.isEmpty()) return

        val sentKeys = mutableListOf<String>()
        dueDrafts.forEach { draft ->
            if (sender.send(draft)) {
                sentKeys.add(draft.deliveryKey)
            }
        }
        store.recordDeliveredAndAdvanceWatermark(sentKeys, now)
    }

    override suspend fun onResync(now: Instant) {
        val prefs = store.read()
        val permissions = NotificationPermissionHelper.currentState(appContext)
        permissionsState.value = permissions
        if (!prefs.isEnabled) return

        if (!permissions.allSchedulePermissionsGranted) {
            store.setEnabled(false)
            return
        }
        store.setWatermark(now)
    }

    @Synchronized
    private fun startObservingSchedule() {
        if (scheduleObserveJob != null) return
        scheduleObserveJob = scope.launch {
            scheduleEventRepository.events
                .distinctUntilChanged()
                .drop(1)
                .debounce(300)
                .collect {
                    onScheduleDataUpdated()
                }
        }
    }

    @Synchronized
    private fun stopObservingSchedule() {
        scheduleObserveJob?.cancel()
        scheduleObserveJob = null
    }
}
