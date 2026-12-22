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
import com.zhelearn.csustplanet.data.overview.OverviewSettingsRepository
import com.zhelearn.csustplanet.data.announcement.AnnouncementRepository
import com.zhelearn.csustplanet.data.appupdate.AppUpdateRepository
import com.zhelearn.csustplanet.data.mooc.MoocRepository
import com.zhelearn.csustplanet.data.calendar.SchoolCalendarRepository
import com.zhelearn.csustplanet.data.calendar.SystemCalendarExporter
import com.zhelearn.csustplanet.data.campusmap.CampusMapRepository
import com.zhelearn.csustplanet.data.physics.PhysicsRepository
import com.zhelearn.csustplanet.data.classrooms.ClassroomRepository
import com.zhelearn.csustplanet.data.UserPreferencesRepository
import com.zhelearn.csustplanet.data.alarm.AlarmScheduler
import com.zhelearn.csustplanet.data.analytics.MatomoLifecycleTracker
import com.zhelearn.csustplanet.data.auth.AuthRepository
import com.zhelearn.csustplanet.data.auth.EncryptedSessionStore
import com.zhelearn.csustplanet.data.chaoxing.ChaoxingAssignmentsRepository
import com.zhelearn.csustplanet.data.notification.CourseLiveUpdateCoordinator
import com.zhelearn.csustplanet.data.notification.ScheduleNotificationCoordinator
import com.zhelearn.csustplanet.data.schedule.CourseScheduleRepository
import com.zhelearn.csustplanet.data.schedule.ScheduleEventRepository
import com.zhelearn.csustplanet.data.electricity.ElectricityRepository
import com.zhelearn.csustplanet.data.exams.ExamScheduleRepository
import com.zhelearn.csustplanet.data.grades.GradeRepository
import com.zhelearn.csustplanet.data.contributors.ContributorsRepository
import com.zhelearn.csustplanet.data.licenses.OpenSourceLicensesRepository
import com.zhelearn.csustplanet.data.profile.ProfileRepository
import com.zhelearn.csustplanet.widget.chaoxing.updateChaoxingAssignmentsWidgets
import com.zhelearn.csustplanet.widget.electricity.updateDormElectricityWidgets
import com.zhelearn.csustplanet.widget.grades.updateGradeAnalysisWidgets
import com.zhelearn.csustplanet.widget.schedule.TodayCoursesWidgetCoordinator
import com.zhelearn.csustplanet.widget.schedule.WeeklyCoursesWidgetCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private const val CAMPUS_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Mobile Safari/537.36"

class CSUSTPlanetApplication : Application() {
    internal val userPreferences by lazy { UserPreferencesRepository(this) }
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    internal val networkReady by lazy {
        applicationScope.async {
            val enabled = userPreferences.readWebVpnEnabled()
            connectionMode = if (enabled) ConnectionMode.WEB_VPN else ConnectionMode.DIRECT
            authRepository.restore()
            connectionMode
        }
    }
    private lateinit var connectionMode: ConnectionMode
    private val networkSession by lazy { CsustSession(userAgent = CAMPUS_USER_AGENT) }
    private val ssoHelper = lazy { SsoHelper(connectionMode, networkSession) }
    private val moocHelper = lazy { MoocHelper(connectionMode, networkSession) }
    private val educationHelper = lazy { EduHelper(connectionMode, networkSession) }
    private val campusCardHelper = lazy { CampusCardHelper(connectionMode, networkSession) }
    private val chaoxingHelper = lazy { ChaoxingHelper(connectionMode, networkSession) }
    internal val authRepository by lazy {
        AuthRepository(
            store = EncryptedSessionStore(this),
            networkSession = lazy { networkSession },
            sso = ssoHelper,
            edu = educationHelper,
            mooc = moocHelper,
            campusCardHelper = campusCardHelper,
            chaoxing = chaoxingHelper,
        )
    }
    internal val physicsRepository by lazy { PhysicsRepository(this, { connectionMode }, authRepository, lazy { networkSession }) }
    internal val classroomRepository by lazy { ClassroomRepository(this, authRepository, educationHelper) }
    internal val overviewSettingsRepository by lazy { OverviewSettingsRepository(this) }
    internal val announcementRepository by lazy { AnnouncementRepository(this) }
    internal val appUpdateRepository by lazy { AppUpdateRepository() }
    internal val schoolCalendarRepository by lazy { SchoolCalendarRepository() }
    internal val systemCalendarExporter by lazy { SystemCalendarExporter(this) }
    internal val campusMapRepository by lazy { CampusMapRepository(this) }
    internal val moocRepository by lazy { MoocRepository(this, authRepository, moocHelper) }
    internal val electricityRepository: ElectricityRepository by lazy {
        ElectricityRepository(this, authRepository, campusCardHelper) { dormId ->
            updateDormElectricityWidgets(this, dormId)
            scheduleNotificationCoordinator.onScheduleDataUpdated()
        }
    }
    internal val profileRepository by lazy { ProfileRepository(authRepository, ssoHelper, educationHelper, moocHelper) }
    internal val licensesRepository by lazy { OpenSourceLicensesRepository(this) }
    internal val contributorsRepository by lazy { ContributorsRepository(this) }
    internal val gradeRepository by lazy {
        GradeRepository(this, authRepository, educationHelper) {
            applicationScope.launch { updateGradeAnalysisWidgets(this@CSUSTPlanetApplication) }.join()
        }
    }
    internal val courseScheduleRepository by lazy { CourseScheduleRepository(this, authRepository, educationHelper) }
    internal val examScheduleRepository by lazy {
        ExamScheduleRepository(this, authRepository, educationHelper)
    }
    internal val chaoxingAssignmentsRepository: ChaoxingAssignmentsRepository by lazy {
        ChaoxingAssignmentsRepository(this, authRepository, chaoxingHelper) {
            applicationScope.launch { updateChaoxingAssignmentsWidgets(this@CSUSTPlanetApplication) }.join()
            scheduleNotificationCoordinator.onScheduleDataUpdated()
        }
    }
    internal val scheduleEventRepository: ScheduleEventRepository by lazy {
        ScheduleEventRepository(this, courseScheduleRepository, physicsRepository, examScheduleRepository,
            moocRepository, chaoxingAssignmentsRepository, electricityRepository)
    }
    internal val alarmScheduler by lazy { AlarmScheduler(this) }
    internal val scheduleNotificationCoordinator: ScheduleNotificationCoordinator by lazy {
        ScheduleNotificationCoordinator(this, scheduleEventRepository, alarmScheduler)
    }
    internal val courseLiveUpdateCoordinator: CourseLiveUpdateCoordinator by lazy {
        CourseLiveUpdateCoordinator(this, courseScheduleRepository, alarmScheduler)
    }
    internal val todayCoursesWidgetCoordinator: TodayCoursesWidgetCoordinator by lazy {
        TodayCoursesWidgetCoordinator(this, courseScheduleRepository, alarmScheduler)
    }
    internal val weeklyCoursesWidgetCoordinator: WeeklyCoursesWidgetCoordinator by lazy {
        WeeklyCoursesWidgetCoordinator(this, courseScheduleRepository, alarmScheduler)
    }

    override fun onCreate() {
        super.onCreate()
        CsustKitAndroid.initialize(this)
        ensureAlarmTasksInitialized()
        startMatomo(BuildConfig.MATOMO_SITE_ID)
    }

    @Synchronized
    internal fun ensureAlarmTasksInitialized() {
        scheduleNotificationCoordinator.start()
        courseLiveUpdateCoordinator.start()
        todayCoursesWidgetCoordinator.start()
        weeklyCoursesWidgetCoordinator.start()
    }

    private fun startMatomo(siteId: Int) {
        val lifecycleTracker = MatomoLifecycleTracker(this, siteId) {
            val state = authRepository.state.value
            state.account?.username.takeUnless { state.isSigningOut }
        }
        applicationScope.launch {
            userPreferences.userAgreementAccepted.distinctUntilChanged().collect(lifecycleTracker::setEnabled)
        }
    }
}
