package com.zhelearn.csustplanet.data.analytics

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.zhelearn.csustplanet.BuildConfig
import org.matomo.sdk.Matomo
import org.matomo.sdk.QueryParams
import org.matomo.sdk.Tracker
import org.matomo.sdk.TrackerBuilder
import org.matomo.sdk.extra.CustomDimension
import org.matomo.sdk.extra.TrackHelper

internal class MatomoLifecycleTracker(
    private val application: Application,
    private val siteId: Int,
    private val currentUserId: () -> String?,
) : DefaultLifecycleObserver {
    private var tracker: Tracker? = null

    fun setEnabled(enabled: Boolean) {
        if (enabled) {
            if (tracker != null) return
            val instance = TrackerBuilder(BuildConfig.MATOMO_URL, siteId, "CSUSTPlanet Android")
                .build(Matomo.getInstance(application))
                .setDispatchInterval(10_000L)
            instance.isOptOut = false
            tracker = instance
            ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        } else {
            val instance = tracker ?: return
            ProcessLifecycleOwner.get().lifecycle.removeObserver(this)
            instance.isOptOut = true
            tracker = null
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        tracker?.let { trackLifecycle(it, "Active") }
    }

    override fun onStop(owner: LifecycleOwner) {
        val instance = tracker ?: return
        trackLifecycle(instance, "Background")
        instance.dispatch()
    }

    private fun trackLifecycle(tracker: Tracker, action: String) {
        val event = TrackHelper.track().event("Lifecycle", action).build()
        event.set(QueryParams.USER_ID, currentUserId())
        CustomDimension.setDimension(
            event,
            BuildConfig.MATOMO_APP_VERSION_DIMENSION_ID,
            "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        )
        CustomDimension.setDimension(
            event,
            BuildConfig.MATOMO_APP_ENVIRONMENT_DIMENSION_ID,
            if (BuildConfig.DEBUG) "Debug" else "Release",
        )
        tracker.track(event)
    }
}
