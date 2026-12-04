package com.zhelearn.csustplanet.data.alarm

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri

internal object ExactAlarmPermission {
    fun isRequired(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    fun isGranted(context: Context): Boolean {
        if (!isRequired()) return true
        val alarmManager = context.applicationContext.getSystemService(AlarmManager::class.java)
        return alarmManager.canScheduleExactAlarms()
    }

    fun openSettings(context: Context): Boolean {
        if (isRequired()) {
            val intent = Intent(
                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                "package:${context.packageName}".toUri(),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startIntentSafely(context, intent)) return true
        }
        val fallback = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            "package:${context.packageName}".toUri(),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startIntentSafely(context, fallback)
    }

    private fun startIntentSafely(context: Context, intent: Intent): Boolean =
        runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
}
