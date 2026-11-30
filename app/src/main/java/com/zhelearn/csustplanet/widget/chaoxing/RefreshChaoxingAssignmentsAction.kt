package com.zhelearn.csustplanet.widget.chaoxing

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.Keep
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import com.zhelearn.csustplanet.CSUSTPlanetApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.milliseconds

@Keep
class RefreshChaoxingAssignmentsAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val request = OneTimeWorkRequestBuilder<RefreshChaoxingAssignmentsWorker>()
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                }
            }
            .build()
        try {
            WorkManager.getInstance(context)
                .enqueueUniqueWork("chaoxing-assignments-widget-refresh", ExistingWorkPolicy.KEEP, request)
                .await()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(CHAOXING_WIDGET_TAG, "Could not enqueue assignments refresh", error)
        }
    }
}

class RefreshChaoxingAssignmentsWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val app = applicationContext as CSUSTPlanetApplication
        return try {
            val ids = GlanceAppWidgetManager(app).getGlanceIds(ChaoxingAssignmentsWidget::class.java)
            if (ids.isNotEmpty()) {
                withTimeout(30_000.milliseconds) {
                    app.networkReady.await()
                    app.chaoxingAssignmentsRepository.refreshAssignments()
                }
            }
            Result.success()
        } catch (_: TimeoutCancellationException) {
            Log.w(CHAOXING_WIDGET_TAG, "Assignments refresh timed out")
            Result.failure()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(CHAOXING_WIDGET_TAG, "Assignments refresh failed: ${error.javaClass.simpleName}")
            Result.failure()
        }
    }
}

internal suspend fun updateChaoxingAssignmentsWidgets(context: Context) {
    try {
        ChaoxingAssignmentsWidget.updateAll(context)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Log.w(CHAOXING_WIDGET_TAG, "Could not update assignments widgets", error)
    }
}
