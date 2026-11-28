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
import com.zhelearn.csustplanet.data.ThemeMode
import com.zhelearn.csustplanet.ui.features.electricity.DormDetailRoute
import com.zhelearn.csustplanet.ui.features.electricity.ElectricityRoute
import com.zhelearn.csustplanet.ui.theme.AppearanceViewModel
import com.zhelearn.csustplanet.ui.theme.CSUSTPlanetTheme
import com.zhelearn.csustplanet.widget.electricity.dormWidgetRequest

private const val PENDING_DORM_WIDGET = "pending_dorm_widget"

class MainActivity : ComponentActivity() {
    private var pendingDormWidget by mutableStateOf<Long?>(null)
    private val appearanceViewModel by viewModels<AppearanceViewModel> {
        viewModelFactory {
            initializer { AppearanceViewModel((application as CSUSTPlanetApplication).userPreferences) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingDormWidget = if (savedInstanceState == null) {
            dormWidgetRequest(intent)
        } else {
            savedInstanceState.getLong(PENDING_DORM_WIDGET, -1).takeIf { it >= 0 }
        }
        enableEdgeToEdge()
        val planetApplication = application as CSUSTPlanetApplication

        setContent {
            val connectionMode by produceState<ConnectionMode?>(null) { value = planetApplication.networkReady.await() }
            val storedThemeMode by appearanceViewModel.themeMode.collectAsStateWithLifecycle()
            val themeMode = storedThemeMode ?: ThemeMode.System
            val saveFailed by appearanceViewModel.saveFailed.collectAsStateWithLifecycle()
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
                    if (activeMode != null && storedThemeMode != null) CSUSTPlanetApp(
                        auth = planetApplication.authRepository,
                        connectionMode = activeMode,
                        preferences = planetApplication.userPreferences,
                        gradeRepository = planetApplication.gradeRepository,
                        profileRepository = planetApplication.profileRepository,
                        licensesRepository = planetApplication.licensesRepository,
                        courseScheduleRepository = planetApplication.courseScheduleRepository,
                        scheduleEventRepository = planetApplication.scheduleEventRepository,
                        electricityRepository = planetApplication.electricityRepository,
                        examScheduleRepository = planetApplication.examScheduleRepository,
                        physicsRepository = planetApplication.physicsRepository,
                        classroomRepository = planetApplication.classroomRepository,
                        overviewSettingsRepository = planetApplication.overviewSettingsRepository,
                        announcementRepository = planetApplication.announcementRepository,
                        schoolCalendarRepository = planetApplication.schoolCalendarRepository,
                        moocRepository = planetApplication.moocRepository,
                        chaoxingAssignmentsRepository = planetApplication.chaoxingAssignmentsRepository,
                        themeMode = themeMode,
                        onThemeModeChange = appearanceViewModel::setThemeMode,
                        themeSaveFailed = saveFailed,
                        onThemeSaveErrorShown = appearanceViewModel::onSaveErrorShown,
                        widgetDestination = pendingDormWidget?.let { if (it == 0L) ElectricityRoute else DormDetailRoute(it) },
                        onWidgetDestinationOpened = { pendingDormWidget = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        dormWidgetRequest(intent)?.let { pendingDormWidget = it }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        pendingDormWidget?.let { outState.putLong(PENDING_DORM_WIDGET, it) }
    }
}
