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

    suspend fun onAlarmTriggered(scheduledAtMillis: Long? = null, actualNow: Instant = Instant.now()) {
        mutex.withLock {
            val effectiveNow = resolveEffectiveNow(scheduledAtMillis, actualNow)
            tasks.forEach { task ->
                runTaskSafely(task, "onAlarm") { task.onAlarm(effectiveNow) }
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
        if (!canScheduleExactAlarms()) {
            cancelLocked()
            return
        }

        val nextTrigger = tasks
            .mapNotNull { task -> runTaskSafely(task, "nextTriggerTime") { task.nextTriggerTime(now) } }
            .filter { it.isAfter(now) }
            .minOrNull()

        if (nextTrigger == null) {
            cancelLocked()
            return
        }

        val targetMillis = nextTrigger.toEpochMilli()
        try {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                targetMillis,
                createPendingIntent(targetMillis),
            )
        } catch (error: SecurityException) {
            Log.w(TAG, "Exact alarm permission rejected while scheduling", error)
            cancelLocked()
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

    private fun alarmIntent(scheduledAtMillis: Long? = null): Intent =
        Intent(appContext, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.actionAlarmTrigger(appContext)
            if (scheduledAtMillis != null) {
                putExtra(AlarmReceiver.EXTRA_SCHEDULED_AT_MILLIS, scheduledAtMillis)
            }
        }

    private fun existingPendingIntent(): PendingIntent? = PendingIntent.getBroadcast(
        appContext,
        ALARM_REQUEST_CODE,
        alarmIntent(),
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun createPendingIntent(scheduledAtMillis: Long): PendingIntent = PendingIntent.getBroadcast(
        appContext,
        ALARM_REQUEST_CODE,
        alarmIntent(scheduledAtMillis),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
