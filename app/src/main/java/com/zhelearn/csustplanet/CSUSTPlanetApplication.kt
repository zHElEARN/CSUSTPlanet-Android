package com.zhelearn.csustplanet

import android.app.Application
import com.zhelearn.csustkit.CsustKitAndroid
import com.zhelearn.csustplanet.data.UserPreferencesRepository

class CSUSTPlanetApplication : Application() {
    internal val userPreferences by lazy { UserPreferencesRepository(this) }

    override fun onCreate() {
        super.onCreate()
        CsustKitAndroid.initialize(this)
    }
}
