package com.zhelearn.csustplanet.data.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.seconds

private const val TAG = "AlarmScheduler"
private const val ALARM_REQUEST_CODE = 1001
private const val EARLY_TRIGGER_TOLERANCE_MILLIS = 2_000L
private val TASK_TIMEOUT = 4.seconds

internal class AlarmScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(AlarmManager::class.java)
    private val tasks = CopyOnWriteArrayList<AlarmTask>()
    private val mutex = Mutex()

    fun register(task: AlarmTask) {
        if (task !in tasks) {
            tasks.add(task)
        }
    }

    fun canScheduleExactAlarms(): Boolean = ExactAlarmPermission.isGranted(appContext)

    suspend fun reschedule(now: Instant = Instant.now()) {
        mutex.withLock {
            rescheduleLocked(now)
        }
    }

    suspend fun onAlarmTriggered(
        scheduledAtMillis: Long? = null,
        targetTaskIds: Set<String>? = null,
        actualNow: Instant = Instant.now(),
    ) {
        mutex.withLock {
            val effectiveNow = resolveEffectiveNow(scheduledAtMillis, actualNow)
            val scheduledAt = scheduledAtMillis?.let(Instant::ofEpochMilli)
            val exactAllowed = canScheduleExactAlarms()
            tasks.forEach { task ->
                if (task.requiresExactAlarm && !exactAllowed) return@forEach
                val isTargeted = targetTaskIds == null || task.id in targetTaskIds
                val isMissedDuringDelay = !isTargeted &&
                    scheduledAt != null &&
                    effectiveNow.isAfter(scheduledAt) &&
                    runTaskSafely(task, "nextTriggerTime") { task.nextTriggerTime(scheduledAt) }
                        ?.let { !it.isAfter(effectiveNow) } == true
                if (isTargeted || isMissedDuringDelay) {
                    runTaskSafely(task, "onAlarm") { task.onAlarm(effectiveNow) }
                }
            }
            rescheduleLocked(maxOf(effectiveNow, Instant.now()))
        }
    }

    suspend fun onSystemResync(now: Instant = Instant.now()) {
        mutex.withLock {
            tasks.forEach { task ->
                runTaskSafely(task, "onResync") { task.onResync(now) }
            }
            rescheduleLocked(maxOf(now, Instant.now()))
        }
    }

    private suspend fun rescheduleLocked(now: Instant) {
        val exactAllowed = canScheduleExactAlarms()
        if (exactAllowed) {
            if (!scheduleEligibleTasksLocked(now, exact = true)) {
                scheduleEligibleTasksLocked(now, exact = false)
            }
        } else {
            scheduleEligibleTasksLocked(now, exact = false)
        }
    }

    private suspend fun scheduleEligibleTasksLocked(now: Instant, exact: Boolean): Boolean {
        val eligibleTasks = if (exact) tasks else tasks.filter { !it.requiresExactAlarm }
        if (eligibleTasks.isEmpty()) {
            cancelLocked()
            return true
        }

        val scheduledTriggers = eligibleTasks.mapNotNull { task ->
            val trigger = runTaskSafely(task, "nextTriggerTime") { task.nextTriggerTime(now) }
                ?.takeIf { it.isAfter(now) }
                ?: return@mapNotNull null
            task.id to trigger
        }
        val nextTrigger = scheduledTriggers.minOfOrNull { it.second }

        if (nextTrigger == null) {
            cancelLocked()
            return true
        }

        val targetTaskIds = scheduledTriggers
            .filter { it.second == nextTrigger }
            .map { it.first }
        val targetMillis = nextTrigger.toEpochMilli()
        val pendingIntent = createPendingIntent(targetMillis, targetTaskIds)
        if (exact) {
            return try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    targetMillis,
                    pendingIntent,
                )
                true
            } catch (error: SecurityException) {
                Log.w(TAG, "Exact alarm permission rejected while scheduling", error)
                false
            }
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                targetMillis,
                pendingIntent,
            )
            return true
        }
    }

    private fun cancelLocked() {
        existingPendingIntent()?.let { pending ->
            alarmManager.cancel(pending)
            pending.cancel()
        }
    }

    private fun resolveEffectiveNow(scheduledAtMillis: Long?, actualNow: Instant): Instant {
        val actualMillis = actualNow.toEpochMilli()
        return if (
            scheduledAtMillis != null &&
            actualMillis < scheduledAtMillis &&
            scheduledAtMillis - actualMillis <= EARLY_TRIGGER_TOLERANCE_MILLIS
        ) {
            Instant.ofEpochMilli(scheduledAtMillis)
        } else {
            actualNow
        }
    }

    private suspend fun <T> runTaskSafely(task: AlarmTask, operation: String, block: suspend () -> T): T? =
        try {
            withTimeout(TASK_TIMEOUT) { block() }
        } catch (_: TimeoutCancellationException) {
            Log.w(TAG, "Alarm task ${task::class.simpleName} timed out during $operation")
            null
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Alarm task ${task::class.simpleName} failed during $operation", error)
            null
        }

    private fun alarmIntent(
        scheduledAtMillis: Long? = null,
        targetTaskIds: List<String>? = null,
    ): Intent =
        Intent(appContext, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.actionAlarmTrigger(appContext)
            if (scheduledAtMillis != null) {
                putExtra(AlarmReceiver.EXTRA_SCHEDULED_AT_MILLIS, scheduledAtMillis)
            }
            if (targetTaskIds != null) {
                putStringArrayListExtra(AlarmReceiver.EXTRA_TARGET_TASK_IDS, ArrayList(targetTaskIds))
            }
        }

    private fun existingPendingIntent(): PendingIntent? = PendingIntent.getBroadcast(
        appContext,
        ALARM_REQUEST_CODE,
        alarmIntent(),
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun createPendingIntent(
        scheduledAtMillis: Long,
        targetTaskIds: List<String>,
    ): PendingIntent = PendingIntent.getBroadcast(
        appContext,
        ALARM_REQUEST_CODE,
        alarmIntent(scheduledAtMillis, targetTaskIds),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
