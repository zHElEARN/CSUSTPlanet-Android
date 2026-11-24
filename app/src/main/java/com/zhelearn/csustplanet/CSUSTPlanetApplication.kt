package com.zhelearn.csustplanet

import android.app.Application
import com.zhelearn.csustkit.ConnectionMode
import com.zhelearn.csustkit.CsustKitAndroid
import com.zhelearn.csustkit.CsustSession
import com.zhelearn.csustkit.EduHelper
import com.zhelearn.csustkit.SsoHelper
import com.zhelearn.csustplanet.data.UserPreferencesRepository
import com.zhelearn.csustplanet.data.auth.AuthRepository
import com.zhelearn.csustplanet.data.auth.EncryptedSessionStore
import com.zhelearn.csustplanet.data.grades.GradeRepository

class CSUSTPlanetApplication : Application() {
    internal val userPreferences by lazy { UserPreferencesRepository(this) }
    internal val networkSession by lazy { CsustSession() }
    internal val authRepository by lazy {
        AuthRepository(
            store = EncryptedSessionStore(this),
            session = lazy { networkSession },
            sso = lazy { SsoHelper(ConnectionMode.DIRECT, networkSession) },
        )
    }
    internal val gradeRepository by lazy {
        GradeRepository(this, authRepository, lazy { EduHelper(ConnectionMode.DIRECT, networkSession) })
    }

    override fun onCreate() {
        super.onCreate()
        CsustKitAndroid.initialize(this)
    }
}
