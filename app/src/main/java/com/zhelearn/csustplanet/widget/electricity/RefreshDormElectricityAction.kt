package com.zhelearn.csustplanet.widget.electricity

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.Keep
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import androidx.work.workDataOf
import com.zhelearn.csustplanet.CSUSTPlanetApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.milliseconds

private const val DORM_ID = "dorm_id"
private const val TAG = "DormElectricityWidget"

@Keep
class RefreshDormElectricityAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val preferences = getAppWidgetState(context, DormElectricityWidget.stateDefinition, glanceId)
        val dormId = preferences[widgetDormIdKey] ?: return
        val request = OneTimeWorkRequestBuilder<RefreshDormElectricityWorker>()
            .setInputData(workDataOf(DORM_ID to dormId))
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                }
            }
            .build()
        try {
            WorkManager.getInstance(context)
                .enqueueUniqueWork("dorm-electricity-widget-$dormId", ExistingWorkPolicy.KEEP, request)
                .await()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Could not enqueue refresh", error)
        }
    }
}

class RefreshDormElectricityWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val dormId = inputData.getLong(DORM_ID, 0)
        val context = applicationContext
        val app = context as CSUSTPlanetApplication
        val hasTarget = GlanceAppWidgetManager(context).getGlanceIds(DormElectricityWidget::class.java)
            .any { id -> getAppWidgetState(context, DormElectricityWidget.stateDefinition, id)[widgetDormIdKey] == dormId }
        if (!hasTarget) return Result.success()

        try {
            withTimeout(30_000.milliseconds) {
                val repository = app.electricityRepository
                val dorm = repository.dao.dorm(dormId)
                if (dorm == null) {
                    updateDormElectricityWidgets(context, dormId)
                    return@withTimeout
                }
                app.networkReady.await()
                repository.query(dorm)
            }
        } catch (_: TimeoutCancellationException) {
            Log.w(TAG, "Electricity refresh timed out")
            return Result.failure()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Could not refresh electricity", error)
            return Result.failure()
        }
        return Result.success()
    }
}

internal suspend fun updateDormElectricityWidgets(context: Context, dormId: Long) {
    val ids = try {
        GlanceAppWidgetManager(context).getGlanceIds(DormElectricityWidget::class.java)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Log.w(TAG, "Could not find electricity widgets", error)
        return
    }

    for (id in ids) {
        try {
            val state = updateAppWidgetState(context, DormElectricityWidget.stateDefinition, id) { current ->
                if (current[widgetDormIdKey] != dormId) return@updateAppWidgetState current
                current.toMutablePreferences().apply {
                    this[widgetRevisionKey] = (current[widgetRevisionKey] ?: 0) + 1
                }
            }
            if (state[widgetDormIdKey] == dormId) DormElectricityWidget.update(context, id)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Could not update electricity widget", error)
        }
    }
}
