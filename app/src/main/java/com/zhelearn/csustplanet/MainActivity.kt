package com.zhelearn.csustplanet

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import com.zhelearn.csustkit.ConnectionMode
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.data.ThemeMode
import com.zhelearn.csustplanet.data.notification.OPEN_COURSE_SCHEDULE_FROM_LIVE_UPDATE
import com.zhelearn.csustplanet.data.notification.OPEN_SCHEDULE_FROM_NOTIFICATION
import com.zhelearn.csustplanet.ui.appupdate.AppUpdateDialogHost
import com.zhelearn.csustplanet.ui.appupdate.AppUpdateViewModel
import com.zhelearn.csustplanet.ui.features.chaoxing.ChaoxingAssignmentsRoute
import com.zhelearn.csustplanet.ui.features.electricity.DormDetailRoute
import com.zhelearn.csustplanet.ui.features.electricity.ElectricityRoute
import com.zhelearn.csustplanet.ui.features.grades.GradeAnalysisRoute
import com.zhelearn.csustplanet.ui.features.schedule.CourseScheduleRoute
import com.zhelearn.csustplanet.ui.profile.UserAgreementDialog
import com.zhelearn.csustplanet.ui.profile.UserAgreementViewModel
import com.zhelearn.csustplanet.ui.theme.AppearanceViewModel
import com.zhelearn.csustplanet.ui.theme.CSUSTPlanetTheme
import com.zhelearn.csustplanet.widget.chaoxing.OPEN_CHAOXING_ASSIGNMENTS_WIDGET
import com.zhelearn.csustplanet.widget.electricity.dormWidgetRequest
import com.zhelearn.csustplanet.widget.grades.OPEN_GRADE_ANALYSIS_WIDGET
import com.zhelearn.csustplanet.widget.schedule.OPEN_COURSE_SCHEDULE_WIDGET

private const val PENDING_DORM_WIDGET = "pending_dorm_widget"
private const val PENDING_GRADE_ANALYSIS_WIDGET = "pending_grade_analysis_widget"
private const val PENDING_CHAOXING_ASSIGNMENTS_WIDGET = "pending_chaoxing_assignments_widget"
private const val PENDING_SCHEDULE_NOTIFICATION = "pending_schedule_notification"
private const val PENDING_COURSE_LIVE_UPDATE = "pending_course_live_update"

private fun dormWidgetDestination(dormId: Long): NavKey =
    if (dormId == 0L) ElectricityRoute else DormDetailRoute(dormId)

private fun Intent.widgetDestination(): NavKey? = when (action) {
    OPEN_GRADE_ANALYSIS_WIDGET -> GradeAnalysisRoute
    OPEN_CHAOXING_ASSIGNMENTS_WIDGET -> ChaoxingAssignmentsRoute
    OPEN_SCHEDULE_FROM_NOTIFICATION -> MainTabRoute(AppTab.Schedule)
    OPEN_COURSE_SCHEDULE_FROM_LIVE_UPDATE,
    OPEN_COURSE_SCHEDULE_WIDGET -> CourseScheduleRoute
    else -> dormWidgetRequest(this)?.let(::dormWidgetDestination)
}

class MainActivity : ComponentActivity() {
    private var pendingWidgetDestination by mutableStateOf<NavKey?>(null)
    private val appearanceViewModel by viewModels<AppearanceViewModel> {
        viewModelFactory {
            initializer { AppearanceViewModel((application as CSUSTPlanetApplication).userPreferences) }
        }
    }
    private val userAgreementViewModel by viewModels<UserAgreementViewModel> {
        viewModelFactory {
            initializer { UserAgreementViewModel((application as CSUSTPlanetApplication).userPreferences) }
        }
    }
    private val appUpdateViewModel by viewModels<AppUpdateViewModel> {
        viewModelFactory {
            initializer {
                val planetApplication = application as CSUSTPlanetApplication
                AppUpdateViewModel(planetApplication.appUpdateRepository, planetApplication.userPreferences)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingWidgetDestination = when {
            savedInstanceState == null -> intent.widgetDestination()
            savedInstanceState.getBoolean(PENDING_GRADE_ANALYSIS_WIDGET) -> GradeAnalysisRoute
            savedInstanceState.getBoolean(PENDING_CHAOXING_ASSIGNMENTS_WIDGET) -> ChaoxingAssignmentsRoute
            savedInstanceState.getBoolean(PENDING_SCHEDULE_NOTIFICATION) -> MainTabRoute(AppTab.Schedule)
            savedInstanceState.getBoolean(PENDING_COURSE_LIVE_UPDATE) -> CourseScheduleRoute
            else -> savedInstanceState.getLong(PENDING_DORM_WIDGET, -1)
                .takeIf { it >= 0 }?.let(::dormWidgetDestination)
        }
        enableEdgeToEdge()
        val planetApplication = application as CSUSTPlanetApplication

        setContent {
            val agreement by userAgreementViewModel.state.collectAsStateWithLifecycle()
            val agreementAccepted = agreement.accepted
            val connectionMode by produceState<ConnectionMode?>(null, agreementAccepted) {
                value = if (agreementAccepted == true) planetApplication.networkReady.await() else null
            }
            val storedThemeMode by appearanceViewModel.themeMode.collectAsStateWithLifecycle()
            val themeMode = storedThemeMode ?: ThemeMode.System
            val saveFailed by appearanceViewModel.saveFailed.collectAsStateWithLifecycle()
            val appUpdateState by appUpdateViewModel.state.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }

            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }

            CSUSTPlanetTheme(darkTheme = darkTheme) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val activeMode = connectionMode
                    if (agreementAccepted == true && activeMode != null && storedThemeMode != null) CSUSTPlanetApp(
                        auth = planetApplication.authRepository,
                        connectionMode = activeMode,
                        preferences = planetApplication.userPreferences,
                        gradeRepository = planetApplication.gradeRepository,
                        profileRepository = planetApplication.profileRepository,
                        licensesRepository = planetApplication.licensesRepository,
                        contributorsRepository = planetApplication.contributorsRepository,
                        courseScheduleRepository = planetApplication.courseScheduleRepository,
                        scheduleEventRepository = planetApplication.scheduleEventRepository,
                        scheduleNotificationCoordinator = planetApplication.scheduleNotificationCoordinator,
                        courseLiveUpdateCoordinator = planetApplication.courseLiveUpdateCoordinator,
                        electricityRepository = planetApplication.electricityRepository,
                        examScheduleRepository = planetApplication.examScheduleRepository,
                        physicsRepository = planetApplication.physicsRepository,
                        classroomRepository = planetApplication.classroomRepository,
                        overviewSettingsRepository = planetApplication.overviewSettingsRepository,
                        announcementRepository = planetApplication.announcementRepository,
                        schoolCalendarRepository = planetApplication.schoolCalendarRepository,
                        systemCalendarExporter = planetApplication.systemCalendarExporter,
                        campusMapRepository = planetApplication.campusMapRepository,
                        moocRepository = planetApplication.moocRepository,
                        chaoxingAssignmentsRepository = planetApplication.chaoxingAssignmentsRepository,
                        themeMode = themeMode,
                        onThemeModeChange = appearanceViewModel::setThemeMode,
                        themeSaveFailed = saveFailed,
                        onThemeSaveErrorShown = appearanceViewModel::onSaveErrorShown,
                        appUpdateState = appUpdateState,
                        onCheckAppUpdate = { appUpdateViewModel.check(manual = true) },
                        onAppUpdateUpToDateNoticeShown = appUpdateViewModel::clearUpToDateNotice,
                        widgetDestination = pendingWidgetDestination,
                        onWidgetDestinationOpened = { pendingWidgetDestination = null },
                    )
                }
                when (agreementAccepted) {
                    true -> AppUpdateDialogHost(appUpdateViewModel)
                    false -> UserAgreementDialog(
                        saving = agreement.saving,
                        saveFailed = agreement.saveFailed,
                        onAccept = userAgreementViewModel::accept,
                        onSaveErrorShown = userAgreementViewModel::clearSaveError,
                    )
                    null -> Unit
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.widgetDestination()?.let { pendingWidgetDestination = it }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        when (val destination = pendingWidgetDestination) {
            GradeAnalysisRoute -> outState.putBoolean(PENDING_GRADE_ANALYSIS_WIDGET, true)
            ChaoxingAssignmentsRoute -> outState.putBoolean(PENDING_CHAOXING_ASSIGNMENTS_WIDGET, true)
            MainTabRoute(AppTab.Schedule) -> outState.putBoolean(PENDING_SCHEDULE_NOTIFICATION, true)
            CourseScheduleRoute -> outState.putBoolean(PENDING_COURSE_LIVE_UPDATE, true)
            ElectricityRoute -> outState.putLong(PENDING_DORM_WIDGET, 0)
            is DormDetailRoute -> outState.putLong(PENDING_DORM_WIDGET, destination.id)
        }
    }
}
