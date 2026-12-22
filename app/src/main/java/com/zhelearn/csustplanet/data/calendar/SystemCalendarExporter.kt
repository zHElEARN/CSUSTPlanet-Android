package com.zhelearn.csustplanet.data.calendar

import android.Manifest
import android.content.ContentProviderOperation
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import com.zhelearn.csustplanet.R
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class SystemCalendarEventDraft(
    val title: String,
    val start: Instant,
    val end: Instant,
    val description: String? = null,
    val location: String? = null,
    val timeZone: ZoneId = ZoneId.systemDefault(),
    val reminderMinutes: List<Int> = emptyList(),
)

internal enum class SystemCalendarIssue {
    PermissionDenied,
    CalendarCreationFailed,
    WriteFailed,
}

@StringRes
internal fun SystemCalendarIssue.errorMessageRes(): Int = when (this) {
    SystemCalendarIssue.PermissionDenied -> R.string.course_schedule_calendar_permission_denied_message
    SystemCalendarIssue.CalendarCreationFailed -> R.string.course_schedule_calendar_create_failed
    SystemCalendarIssue.WriteFailed -> R.string.course_schedule_calendar_export_failed
}

internal class SystemCalendarException(
    val issue: SystemCalendarIssue,
    cause: Throwable? = null,
) : Exception(cause)

internal object SystemCalendarPermissions {
    val required: Array<String> = arrayOf(
        Manifest.permission.READ_CALENDAR,
        Manifest.permission.WRITE_CALENDAR,
    )

    fun isGranted(context: Context): Boolean = required.all { permission ->
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }
}

internal class SystemCalendarExporter(context: Context) {
    private val appContext = context.applicationContext
    private val mutex = Mutex()

    internal fun string(@StringRes resId: Int, vararg args: Any): String =
        appContext.getString(resId, *args)

    suspend fun addEvents(
        drafts: List<SystemCalendarEventDraft>,
        suffix: String,
    ) = mutex.withLock {
        withContext(Dispatchers.IO) {
            requirePermission()
            val calendarId = getOrCreateLocalCalendar(suffix)
            val newDrafts = drafts
                .distinctBy { Triple(it.title, it.start, it.end) }
                .filterNot { eventExists(calendarId, it) }
            insertEventsInBatches(calendarId, newDrafts)
        }
    }

    suspend fun replaceEvents(
        drafts: List<SystemCalendarEventDraft>,
        suffix: String,
        from: Instant,
        to: Instant,
    ) = mutex.withLock {
        withContext(Dispatchers.IO) {
            requirePermission()
            val calendarId = getOrCreateLocalCalendar(suffix)
            deleteEventsInRange(calendarId, from, to)
            insertEventsInBatches(calendarId, drafts)
        }
    }

    private fun requirePermission() {
        if (!SystemCalendarPermissions.isGranted(appContext)) {
            throw SystemCalendarException(SystemCalendarIssue.PermissionDenied)
        }
    }

    private fun getOrCreateLocalCalendar(suffix: String): Long {
        val displayName = CALENDAR_TITLE_PREFIX + suffix
        findLocalCalendarId(displayName)?.let { return it }

        val values = ContentValues().apply {
            put(CalendarContract.Calendars.ACCOUNT_NAME, LOCAL_ACCOUNT_NAME)
            put(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
            put(CalendarContract.Calendars.OWNER_ACCOUNT, LOCAL_ACCOUNT_NAME)
            put(CalendarContract.Calendars.NAME, displayName)
            put(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, displayName)
            put(CalendarContract.Calendars.CALENDAR_COLOR, DEFAULT_CALENDAR_COLOR)
            put(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL, CalendarContract.Calendars.CAL_ACCESS_OWNER)
            put(CalendarContract.Calendars.CALENDAR_TIME_ZONE, DEFAULT_CALENDAR_TIME_ZONE)
            put(CalendarContract.Calendars.VISIBLE, 1)
            put(CalendarContract.Calendars.SYNC_EVENTS, 1)
            put(CalendarContract.Calendars.CAN_ORGANIZER_RESPOND, 0)
            put(
                CalendarContract.Calendars.ALLOWED_REMINDERS,
                "${CalendarContract.Reminders.METHOD_DEFAULT},${CalendarContract.Reminders.METHOD_ALERT}",
            )
        }

        val insertedUri = runCalendarOperation(SystemCalendarIssue.CalendarCreationFailed) {
            appContext.contentResolver.insert(
                CalendarContract.Calendars.CONTENT_URI.asLocalSyncAdapterUri(),
                values,
            )
        } ?: throw SystemCalendarException(SystemCalendarIssue.CalendarCreationFailed)

        val id = runCatching { ContentUris.parseId(insertedUri) }.getOrDefault(-1L)
        if (id < 0L) {
            throw SystemCalendarException(SystemCalendarIssue.CalendarCreationFailed)
        }
        return id
    }

    private fun findLocalCalendarId(displayName: String): Long? {
        val projection = arrayOf(CalendarContract.Calendars._ID)
        val selection = "${CalendarContract.Calendars.ACCOUNT_NAME} = ? AND " +
            "${CalendarContract.Calendars.ACCOUNT_TYPE} = ? AND " +
            "(${CalendarContract.Calendars.NAME} = ? OR ${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} = ?) AND " +
            "${CalendarContract.Calendars.DELETED} = 0"
        val selectionArgs = arrayOf(
            LOCAL_ACCOUNT_NAME,
            CalendarContract.ACCOUNT_TYPE_LOCAL,
            displayName,
            displayName,
        )

        return runCalendarOperation(SystemCalendarIssue.WriteFailed) {
            appContext.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else null
            }
        }
    }

    private fun eventExists(calendarId: Long, draft: SystemCalendarEventDraft): Boolean {
        val projection = arrayOf(CalendarContract.Events._ID)
        val selection = "${CalendarContract.Events.CALENDAR_ID} = ? AND " +
            "${CalendarContract.Events.TITLE} = ? AND " +
            "${CalendarContract.Events.DTSTART} = ? AND " +
            "${CalendarContract.Events.DTEND} = ? AND " +
            "${CalendarContract.Events.DELETED} = 0"
        val selectionArgs = arrayOf(
            calendarId.toString(),
            draft.title,
            draft.start.toEpochMilli().toString(),
            draft.end.toEpochMilli().toString(),
        )

        return runCalendarOperation(SystemCalendarIssue.WriteFailed) {
            appContext.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                null,
            )?.use { cursor ->
                cursor.moveToFirst()
            } ?: false
        }
    }

    private fun deleteEventsInRange(calendarId: Long, from: Instant, to: Instant) {
        val fromMillis = from.toEpochMilli().toString()
        val toMillis = to.toEpochMilli().toString()
        val selection = "${CalendarContract.Events.CALENDAR_ID} = ? AND (" +
            "(${CalendarContract.Events.DTSTART} < ? AND ${CalendarContract.Events.DTEND} > ?) OR " +
            "(${CalendarContract.Events.DTSTART} >= ? AND ${CalendarContract.Events.DTSTART} < ?))"
        val selectionArgs = arrayOf(
            calendarId.toString(),
            toMillis,
            fromMillis,
            fromMillis,
            toMillis,
        )

        runCalendarOperation(SystemCalendarIssue.WriteFailed) {
            appContext.contentResolver.delete(
                CalendarContract.Events.CONTENT_URI.asLocalSyncAdapterUri(),
                selection,
                selectionArgs,
            )
        }
    }

    private fun insertEventsInBatches(calendarId: Long, drafts: List<SystemCalendarEventDraft>) {
        if (drafts.isEmpty()) return

        for (chunk in drafts.chunked(BATCH_EVENT_CHUNK_SIZE)) {
            val operations = ArrayList<ContentProviderOperation>(chunk.size * 3)
            for (draft in chunk) {
                val eventOpIndex = operations.size
                val reminders = draft.reminderMinutes.map { it.coerceAtLeast(0) }.distinct()

                val eventBuilder = ContentProviderOperation.newInsert(CalendarContract.Events.CONTENT_URI)
                    .withValue(CalendarContract.Events.CALENDAR_ID, calendarId)
                    .withValue(CalendarContract.Events.TITLE, draft.title)
                    .withValue(CalendarContract.Events.DTSTART, draft.start.toEpochMilli())
                    .withValue(CalendarContract.Events.DTEND, draft.end.toEpochMilli())
                    .withValue(CalendarContract.Events.EVENT_TIMEZONE, draft.timeZone.id)
                    .withValue(CalendarContract.Events.HAS_ALARM, if (reminders.isNotEmpty()) 1 else 0)
                    .withValue(CalendarContract.Events.STATUS, CalendarContract.Events.STATUS_CONFIRMED)
                    .withValue(CalendarContract.Events.AVAILABILITY, CalendarContract.Events.AVAILABILITY_BUSY)

                if (draft.description != null) {
                    eventBuilder.withValue(CalendarContract.Events.DESCRIPTION, draft.description)
                }
                if (draft.location != null) {
                    eventBuilder.withValue(CalendarContract.Events.EVENT_LOCATION, draft.location)
                }
                operations.add(eventBuilder.build())

                for (minutes in reminders) {
                    operations.add(
                        ContentProviderOperation.newInsert(CalendarContract.Reminders.CONTENT_URI)
                            .withValueBackReference(CalendarContract.Reminders.EVENT_ID, eventOpIndex)
                            .withValue(CalendarContract.Reminders.MINUTES, minutes)
                            .withValue(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
                            .build(),
                    )
                }
            }

            runCalendarOperation(SystemCalendarIssue.WriteFailed) {
                appContext.contentResolver.applyBatch(CalendarContract.AUTHORITY, operations)
            }
        }
    }

    private inline fun <T> runCalendarOperation(
        fallbackIssue: SystemCalendarIssue,
        block: () -> T,
    ): T = try {
        block()
    } catch (error: SecurityException) {
        throw SystemCalendarException(SystemCalendarIssue.PermissionDenied, error)
    } catch (error: Exception) {
        throw SystemCalendarException(fallbackIssue, error)
    }

    private fun Uri.asLocalSyncAdapterUri(): Uri = buildUpon()
        .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
        .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, LOCAL_ACCOUNT_NAME)
        .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
        .build()

    private companion object {
        const val CALENDAR_TITLE_PREFIX = "云岭星球 - "
        const val LOCAL_ACCOUNT_NAME = "云岭星球"
        const val DEFAULT_CALENDAR_TIME_ZONE = "Asia/Shanghai"
        const val DEFAULT_CALENDAR_COLOR = 0xFF1A73E8.toInt()
        const val BATCH_EVENT_CHUNK_SIZE = 40
    }
}
