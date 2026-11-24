package com.zhelearn.csustplanet

import android.app.Application
import com.zhelearn.csustkit.CsustKitAndroid

class CSUSTPlanetApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CsustKitAndroid.initialize(this)
    }
}
