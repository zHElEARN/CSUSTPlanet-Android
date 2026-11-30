package com.zhelearn.csustplanet.widget.grades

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

private const val TAG = "GradeAnalysisWidget"

@Keep
class RefreshGradeAnalysisAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val request = OneTimeWorkRequestBuilder<RefreshGradeAnalysisWorker>()
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                }
            }
            .build()
        try {
            WorkManager.getInstance(context)
                .enqueueUniqueWork("grade-analysis-widget-refresh", ExistingWorkPolicy.KEEP, request)
                .await()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Could not enqueue grade refresh", error)
        }
    }
}

class RefreshGradeAnalysisWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val app = applicationContext as CSUSTPlanetApplication
        return try {
            val ids = GlanceAppWidgetManager(app).getGlanceIds(GradeAnalysisWidget::class.java)
            if (ids.isNotEmpty()) {
                withTimeout(30_000.milliseconds) {
                    app.networkReady.await()
                    app.gradeRepository.refreshGrades()
                }
            }
            Result.success()
        } catch (_: TimeoutCancellationException) {
            Log.w(TAG, "Grade refresh timed out")
            Result.failure()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Could not refresh grades", error)
            Result.failure()
        }
    }
}

internal suspend fun updateGradeAnalysisWidgets(context: Context) {
    try {
        GradeAnalysisWidget.updateAll(context)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Log.w(TAG, "Could not update grade widgets", error)
    }
}
