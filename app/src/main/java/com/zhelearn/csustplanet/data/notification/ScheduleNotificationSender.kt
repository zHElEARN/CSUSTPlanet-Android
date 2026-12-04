package com.zhelearn.csustplanet.data.notification

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.zhelearn.csustplanet.MainActivity
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.schedule.ScheduleEventKind
import com.zhelearn.csustplanet.data.schedule.ScheduleText
import com.zhelearn.csustplanet.data.schedule.schoolZone
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

internal const val OPEN_SCHEDULE_FROM_NOTIFICATION = "com.zhelearn.csustplanet.OPEN_SCHEDULE_FROM_NOTIFICATION"
private const val SCHEDULE_REMINDER_CHANNEL_ID = "schedule_reminders"
private const val SCHEDULE_NOTIFICATION_ID = 0
private const val CONTENT_INTENT_REQUEST_CODE = 1001

internal class ScheduleNotificationSender(context: Context) {
    private val appContext = context.applicationContext
    private val notificationManager = NotificationManagerCompat.from(appContext)

    fun ensureChannel() {
        val channel = NotificationChannel(
            SCHEDULE_REMINDER_CHANNEL_ID,
            appContext.getString(R.string.schedule_notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = appContext.getString(R.string.schedule_notification_channel_description)
        }
        val systemManager = appContext.getSystemService(NotificationManager::class.java)
        systemManager.createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission")
    fun send(draft: ScheduleNotificationDraft): Boolean {
        if (!NotificationPermissionHelper.isNotificationGranted(appContext)) return false
        ensureChannel()

        val title = resolveScheduleText(draft.title)
        val subText = draft.subtitle?.takeIf { it.isNotBlank() } ?: kindTitle(draft.kind)
        val timeText = formatEventTime(draft.eventTime)
        val timingText = when (draft.kind) {
            ScheduleEventKind.Assignment,
            ScheduleEventKind.ChaoxingAssignment -> appContext.getString(R.string.schedule_notification_timing_deadline, timeText)
            ScheduleEventKind.Electricity -> appContext.getString(R.string.schedule_notification_timing_electricity, timeText)
            ScheduleEventKind.Course,
            ScheduleEventKind.PhysicsExperiment,
            ScheduleEventKind.Exam,
            ScheduleEventKind.Custom -> appContext.getString(R.string.schedule_notification_timing_start, timeText)
        }
        val body = draft.location?.takeIf { it.isNotBlank() }?.let { location ->
            appContext.getString(R.string.schedule_notification_body_with_location, timingText, location)
        } ?: timingText

        val contentIntent = PendingIntent.getActivity(
            appContext,
            CONTENT_INTENT_REQUEST_CODE,
            Intent(appContext, MainActivity::class.java).apply {
                action = OPEN_SCHEDULE_FROM_NOTIFICATION
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(appContext, SCHEDULE_REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setSubText(subText)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        notificationManager.notify(draft.identifier, SCHEDULE_NOTIFICATION_ID, notification)
        return true
    }

    private fun resolveScheduleText(text: ScheduleText): String = when (text) {
        is ScheduleText.Literal -> text.value
        is ScheduleText.Resource -> appContext.getString(text.id, *text.arguments.toTypedArray())
        is ScheduleText.Date -> formatInstant(text.value, R.string.schedule_detail_date_pattern)
        is ScheduleText.DateTime -> formatInstant(text.value, R.string.schedule_detail_datetime_pattern)
        is ScheduleText.WeekdayDateTime -> formatInstant(text.value, R.string.schedule_detail_weekday_datetime_pattern)
    }

    private fun formatEventTime(instant: Instant): String =
        formatInstant(instant, R.string.schedule_notification_time_pattern)

    private fun formatInstant(instant: Instant, patternRes: Int): String {
        val pattern = appContext.getString(patternRes)
        return DateTimeFormatter.ofPattern(pattern, Locale.SIMPLIFIED_CHINESE)
            .withZone(schoolZone)
            .format(instant)
    }

    private fun kindTitle(kind: ScheduleEventKind): String = appContext.getString(
        when (kind) {
            ScheduleEventKind.Course -> R.string.schedule_kind_course
            ScheduleEventKind.PhysicsExperiment -> R.string.schedule_kind_physics
            ScheduleEventKind.Exam -> R.string.schedule_kind_exam
            ScheduleEventKind.Assignment -> R.string.schedule_kind_assignment
            ScheduleEventKind.ChaoxingAssignment -> R.string.schedule_kind_chaoxing
            ScheduleEventKind.Electricity -> R.string.schedule_kind_electricity
            ScheduleEventKind.Custom -> R.string.schedule_kind_custom
        },
    )
}
