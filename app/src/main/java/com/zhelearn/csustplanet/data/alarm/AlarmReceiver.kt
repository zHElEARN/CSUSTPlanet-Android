package com.zhelearn.csustplanet.data.alarm

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.zhelearn.csustplanet.CSUSTPlanetApplication
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private const val TAG = "AlarmReceiver"

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val app = context.applicationContext as? CSUSTPlanetApplication ?: return
        val isAlarmTrigger = action == actionAlarmTrigger(context)
        val isResyncTrigger = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED)

        if (!isAlarmTrigger && !isResyncTrigger) return

        val scheduledAtMillis = intent.getLongExtra(EXTRA_SCHEDULED_AT_MILLIS, -1L).takeIf { it > 0L }
        val targetTaskIds = intent.getStringArrayListExtra(EXTRA_TARGET_TASK_IDS)?.toSet()
        val pendingResult = goAsync()
        val now = Instant.now()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                app.ensureAlarmTasksInitialized()
                if (isAlarmTrigger) {
                    app.alarmScheduler.onAlarmTriggered(
                        scheduledAtMillis = scheduledAtMillis,
                        targetTaskIds = targetTaskIds,
                        actualNow = now,
                    )
                } else {
                    app.alarmScheduler.onSystemResync(now)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Alarm broadcast failed for action=$action", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    internal companion object {
        const val EXTRA_SCHEDULED_AT_MILLIS = "scheduled_at_millis"
        const val EXTRA_TARGET_TASK_IDS = "target_task_ids"

        fun actionAlarmTrigger(context: Context): String = "${context.packageName}.ACTION_ALARM_TRIGGER"
    }
}
