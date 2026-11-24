package com.zhelearn.csustplanet

import android.app.Application
import com.zhelearn.csustkit.CampusCardHelper
import com.zhelearn.csustkit.ChaoxingHelper
import com.zhelearn.csustkit.ConnectionMode
import com.zhelearn.csustkit.CsustKitAndroid
import com.zhelearn.csustkit.CsustSession
import com.zhelearn.csustkit.EduHelper
import com.zhelearn.csustkit.MoocHelper
import com.zhelearn.csustkit.SsoHelper
import com.zhelearn.csustplanet.data.UserPreferencesRepository
import com.zhelearn.csustplanet.data.auth.AuthRepository
import com.zhelearn.csustplanet.data.auth.EncryptedSessionStore
import com.zhelearn.csustplanet.data.chaoxing.ChaoxingAssignmentsRepository
import com.zhelearn.csustplanet.data.exams.ExamScheduleRepository
import com.zhelearn.csustplanet.data.grades.GradeRepository

class CSUSTPlanetApplication : Application() {
    internal val userPreferences by lazy { UserPreferencesRepository(this) }
    private val networkSession by lazy { CsustSession() }
    private val educationHelper = lazy { EduHelper(ConnectionMode.DIRECT, networkSession) }
    private val chaoxingHelper = lazy { ChaoxingHelper(ConnectionMode.DIRECT, networkSession) }
    internal val authRepository by lazy {
        AuthRepository(
            store = EncryptedSessionStore(this),
            networkSession = lazy { networkSession },
            sso = lazy { SsoHelper(ConnectionMode.DIRECT, networkSession) },
            edu = educationHelper,
            mooc = lazy { MoocHelper(ConnectionMode.DIRECT, networkSession) },
            campusCardHelper = lazy { CampusCardHelper(ConnectionMode.DIRECT, networkSession) },
            chaoxing = chaoxingHelper,
        )
    }
    internal val gradeRepository by lazy {
        GradeRepository(this, authRepository, educationHelper)
    }
    internal val examScheduleRepository by lazy {
        ExamScheduleRepository(this, authRepository, educationHelper)
    }
    internal val chaoxingAssignmentsRepository by lazy {
        ChaoxingAssignmentsRepository(this, authRepository, chaoxingHelper)
    }

    override fun onCreate() {
        super.onCreate()
        CsustKitAndroid.initialize(this)
        authRepository.restore()
    }
}
