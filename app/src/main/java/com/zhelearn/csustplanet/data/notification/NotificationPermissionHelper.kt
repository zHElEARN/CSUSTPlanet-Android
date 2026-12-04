package com.zhelearn.csustplanet.data.notification

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.zhelearn.csustplanet.data.alarm.ExactAlarmPermission

internal data class NotificationPermissionState(
    val notificationGranted: Boolean,
    val exactAlarmGranted: Boolean,
    val promotedNotificationGranted: Boolean = true,
) {
    val allSchedulePermissionsGranted: Boolean
        get() = notificationGranted && exactAlarmGranted

    val allLiveUpdatePermissionsGranted: Boolean
        get() = notificationGranted && exactAlarmGranted
}

internal object NotificationPermissionHelper {
    fun requiresRuntimeNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun requiresExactAlarmPermission(): Boolean = ExactAlarmPermission.isRequired()

    fun requiresPromotedNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA

    fun isNotificationGranted(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun shouldShowNotificationRationale(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val activity = context.findActivity() ?: return false
        return ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
    }

    fun isExactAlarmGranted(context: Context): Boolean = ExactAlarmPermission.isGranted(context)

    fun isPromotedNotificationGranted(context: Context): Boolean {
        if (!requiresPromotedNotificationPermission()) return true
        return NotificationManagerCompat.from(context).canPostPromotedNotifications()
    }

    fun currentState(context: Context): NotificationPermissionState = NotificationPermissionState(
        notificationGranted = isNotificationGranted(context),
        exactAlarmGranted = isExactAlarmGranted(context),
        promotedNotificationGranted = isPromotedNotificationGranted(context),
    )

    fun openAppNotificationSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startIntentSafely(context, intent) || openAppDetailsSettings(context)
    }

    fun openExactAlarmSettings(context: Context): Boolean = ExactAlarmPermission.openSettings(context)

    fun openPromotedNotificationSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startIntentSafely(context, intent)) return true
        }
        return openAppNotificationSettings(context)
    }

    fun openAppDetailsSettings(context: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            "package:${context.packageName}".toUri(),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startIntentSafely(context, intent)
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    private fun startIntentSafely(context: Context, intent: Intent): Boolean =
        runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
}
