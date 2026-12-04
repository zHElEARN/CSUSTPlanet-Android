package com.zhelearn.csustplanet.data.notification

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.zhelearn.csustplanet.MainActivity
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.schedule.schoolZone
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

internal const val OPEN_COURSE_SCHEDULE_FROM_LIVE_UPDATE = "com.zhelearn.csustplanet.OPEN_COURSE_SCHEDULE_FROM_LIVE_UPDATE"
private const val COURSE_LIVE_UPDATE_CHANNEL_ID = "course_live_updates"
private const val COURSE_LIVE_UPDATE_NOTIFICATION_ID = 2001
private const val CONTENT_INTENT_REQUEST_CODE = 2001
private const val EXTRA_SESSION_KEY = "com.zhelearn.csustplanet.extra.LIVE_UPDATE_SESSION_KEY"
private const val SEGMENT_UPCOMING_LENGTH = 16
private const val SEGMENT_IN_PROGRESS_LENGTH = 84
private const val PROGRESS_UPCOMING = 5
private const val PROGRESS_IN_PROGRESS = 61
private const val PROGRESS_ENDED = 100
private val COLOR_UPCOMING = Color.parseColor("#F59E0B")
private val COLOR_IN_PROGRESS = Color.parseColor("#06B6D4")

internal class CourseLiveUpdateSender(context: Context) {
    private val appContext = context.applicationContext
    private val notificationManager = NotificationManagerCompat.from(appContext)
    private val systemNotificationManager = appContext.getSystemService(NotificationManager::class.java)
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.SIMPLIFIED_CHINESE).withZone(schoolZone)

    fun ensureChannel() {
        val channel = NotificationChannel(
            COURSE_LIVE_UPDATE_CHANNEL_ID,
            appContext.getString(R.string.course_live_update_title),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = appContext.getString(R.string.course_live_update_channel_description)
        }
        systemNotificationManager.createNotificationChannel(channel)
    }

    fun activeSessionKey(): String? = runCatching {
        systemNotificationManager.activeNotifications
            .firstOrNull { it.id == COURSE_LIVE_UPDATE_NOTIFICATION_ID && it.tag == null }
            ?.notification
            ?.extras
            ?.getString(EXTRA_SESSION_KEY)
    }.getOrNull()

    @SuppressLint("MissingPermission")
    fun show(state: CourseLiveUpdateState, now: Instant, silent: Boolean): Boolean {
        if (!NotificationPermissionHelper.isNotificationGranted(appContext)) return false
        ensureChannel()

        val occurrence = state.occurrence
        val phaseText = appContext.getString(
            when (state.phase) {
                CourseLiveUpdatePhase.Upcoming -> R.string.course_live_update_phase_upcoming
                CourseLiveUpdatePhase.InProgress -> R.string.course_live_update_phase_in_progress
                CourseLiveUpdatePhase.Ended -> R.string.course_live_update_phase_ended
            },
        )
        val subText = appContext.getString(
            R.string.course_live_update_subtext,
            phaseText,
            timeFormatter.format(occurrence.start),
            timeFormatter.format(occurrence.end),
        )
        val body = listOfNotNull(
            occurrence.classroom?.takeIf { it.isNotBlank() },
            occurrence.teacher?.takeIf { it.isNotBlank() },
        ).joinToString("  ")

        val contentIntent = PendingIntent.getActivity(
            appContext,
            CONTENT_INTENT_REQUEST_CODE,
            Intent(appContext, MainActivity::class.java).apply {
                action = OPEN_COURSE_SCHEDULE_FROM_LIVE_UPDATE
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val timeoutMillis = (
            occurrence.end.plus(CourseLiveUpdatePlan.RECENTLY_FINISHED_THRESHOLD).toEpochMilli() -
                now.toEpochMilli()
            ).coerceAtLeast(1_000L)

        val isAlreadyActive = activeSessionKey() != null
        val builder = NotificationCompat.Builder(appContext, COURSE_LIVE_UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(occurrence.courseName)
            .setSubText(subText)
            .setShortCriticalText(phaseText)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setRequestPromotedOngoing(true)
            .setSilent(silent && !isAlreadyActive)
            .setOnlyAlertOnce(silent)
            .setTimeoutAfter(timeoutMillis)
            .setContentIntent(contentIntent)
            .addExtras(Bundle().apply { putString(EXTRA_SESSION_KEY, occurrence.sessionKey) })

        if (body.isNotEmpty()) {
            builder.setContentText(body)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            builder.setStyle(buildProgressStyle(state.phase))
        } else if (body.isNotEmpty()) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(body))
        }

        when (state.phase) {
            CourseLiveUpdatePhase.Upcoming -> {
                builder
                    .setShowWhen(true)
                    .setWhen(occurrence.start.toEpochMilli())
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
            }
            CourseLiveUpdatePhase.InProgress -> {
                builder
                    .setShowWhen(true)
                    .setWhen(occurrence.end.toEpochMilli())
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
            }
            CourseLiveUpdatePhase.Ended -> {
                builder
                    .setShowWhen(false)
                    .setUsesChronometer(false)
            }
        }

        notificationManager.notify(COURSE_LIVE_UPDATE_NOTIFICATION_ID, builder.build())
        return true
    }

    fun cancel() {
        notificationManager.cancel(COURSE_LIVE_UPDATE_NOTIFICATION_ID)
    }

    private fun buildProgressStyle(phase: CourseLiveUpdatePhase): NotificationCompat.ProgressStyle {
        val (progress, trackerIconRes) = when (phase) {
            CourseLiveUpdatePhase.Upcoming -> PROGRESS_UPCOMING to R.drawable.ic_live_update_upcoming
            CourseLiveUpdatePhase.InProgress -> PROGRESS_IN_PROGRESS to R.drawable.ic_live_update_in_progress
            CourseLiveUpdatePhase.Ended -> PROGRESS_ENDED to R.drawable.ic_live_update_ended
        }
        return NotificationCompat.ProgressStyle()
            .setStyledByProgress(true)
            .setProgress(progress)
            .setProgressTrackerIcon(IconCompat.createWithResource(appContext, trackerIconRes))
            .setProgressSegments(
                listOf(
                    NotificationCompat.ProgressStyle.Segment(SEGMENT_UPCOMING_LENGTH).setColor(COLOR_UPCOMING),
                    NotificationCompat.ProgressStyle.Segment(SEGMENT_IN_PROGRESS_LENGTH).setColor(COLOR_IN_PROGRESS),
                ),
            )
            .setProgressPoints(
                listOf(
                    NotificationCompat.ProgressStyle.Point(SEGMENT_UPCOMING_LENGTH).setColor(COLOR_IN_PROGRESS),
                ),
            )
    }
}
