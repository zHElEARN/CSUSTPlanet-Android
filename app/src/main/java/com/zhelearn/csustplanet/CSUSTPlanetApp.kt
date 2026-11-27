package com.zhelearn.csustplanet

import androidx.annotation.StringRes
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.zhelearn.csustkit.ConnectionMode
import com.zhelearn.csustplanet.data.overview.OverviewSettingsRepository
import com.zhelearn.csustplanet.ui.features.overview.OverviewSettingsRoute
import com.zhelearn.csustplanet.ui.features.overview.overviewSettingsEntry
import com.zhelearn.csustplanet.data.announcement.AnnouncementRepository
import com.zhelearn.csustplanet.ui.features.announcement.AnnouncementRoute
import com.zhelearn.csustplanet.ui.features.announcement.announcementEntry
import com.zhelearn.csustplanet.data.UserPreferencesRepository
import com.zhelearn.csustplanet.data.ThemeMode
import com.zhelearn.csustplanet.data.auth.AuthRepository
import com.zhelearn.csustplanet.data.auth.AuthState
import com.zhelearn.csustplanet.data.chaoxing.ChaoxingAssignmentsRepository
import com.zhelearn.csustplanet.data.mooc.MoocRepository
import com.zhelearn.csustplanet.data.calendar.SchoolCalendarRepository
import com.zhelearn.csustplanet.data.physics.PhysicsRepository
import com.zhelearn.csustplanet.ui.features.physics.physicsEntries
import com.zhelearn.csustplanet.data.classrooms.ClassroomRepository
import com.zhelearn.csustplanet.ui.features.classrooms.classroomEntry
import com.zhelearn.csustplanet.ui.features.calendar.schoolCalendarEntries
import com.zhelearn.csustplanet.ui.features.eval.evalEntry
import com.zhelearn.csustplanet.ui.features.mooc.moocEntries
import com.zhelearn.csustplanet.ui.features.mooc.AssignmentsRoute
import com.zhelearn.csustplanet.data.schedule.CourseScheduleRepository
import com.zhelearn.csustplanet.data.schedule.ScheduleEventRepository
import com.zhelearn.csustplanet.ui.features.schedule.courseScheduleEntries
import com.zhelearn.csustplanet.ui.features.schedule.CourseScheduleRoute
import com.zhelearn.csustplanet.ui.features.overview.OverviewRoute
import com.zhelearn.csustplanet.ui.features.overview.OverviewViewModel
import com.zhelearn.csustplanet.ui.features.overview.overviewSubtitle
import com.zhelearn.csustplanet.data.electricity.ElectricityRepository
import com.zhelearn.csustplanet.ui.features.electricity.electricityEntries
import com.zhelearn.csustplanet.ui.features.electricity.ElectricityRoute
import com.zhelearn.csustplanet.ui.features.electricity.DormDetailRoute
import com.zhelearn.csustplanet.data.exams.ExamScheduleRepository
import com.zhelearn.csustplanet.data.grades.GradeRecord
import com.zhelearn.csustplanet.data.grades.GradeRepository
import com.zhelearn.csustplanet.data.profile.ProfileRepository
import com.zhelearn.csustplanet.data.licenses.OpenSourceLicensesRepository
import com.zhelearn.csustplanet.ui.auth.LoginScreen
import com.zhelearn.csustplanet.ui.auth.LoginViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zhelearn.csustplanet.ui.auth.ReloginCaptchaDialog
import com.zhelearn.csustplanet.ui.components.SnackbarMessage
import com.zhelearn.csustplanet.ui.components.AppBarTitle
import com.zhelearn.csustplanet.ui.features.FeaturesScreen
import com.zhelearn.csustplanet.ui.features.campusmap.campusMapEntry
import com.zhelearn.csustplanet.ui.features.schedule.ScheduleRoute
import com.zhelearn.csustplanet.ui.features.chaoxing.chaoxingAssignmentsEntries
import com.zhelearn.csustplanet.ui.features.chaoxing.ChaoxingAssignmentsRoute
import com.zhelearn.csustplanet.ui.features.exams.examScheduleEntry
import com.zhelearn.csustplanet.ui.features.exams.ExamScheduleRoute
import com.zhelearn.csustplanet.ui.features.examquery.examQueryEntry
import com.zhelearn.csustplanet.ui.features.webvpn.webVpnConverterEntry
import com.zhelearn.csustplanet.ui.features.recharge.electricityRechargeEntry
import com.zhelearn.csustplanet.ui.features.grades.gradeEntries
import com.zhelearn.csustplanet.ui.profile.network.NetworkSettingsScreen
import com.zhelearn.csustplanet.ui.profile.network.NetworkSettingsViewModel
import com.zhelearn.csustplanet.ui.profile.aboutEntries
import com.zhelearn.csustplanet.ui.profile.UserAgreementScreen
import com.zhelearn.csustplanet.ui.profile.FeedbackScreen
import com.zhelearn.csustplanet.ui.profile.FeedbackSurveyScreen
import com.zhelearn.csustplanet.ui.profile.ProfileScreen
import com.zhelearn.csustplanet.ui.profile.ProfileDetailScreen
import com.zhelearn.csustplanet.ui.profile.ProfileDetailViewModel
import kotlinx.serialization.Serializable
import kotlinx.coroutines.flow.combine

private fun navigationFadeTransition(): ContentTransform =
    fadeIn(animationSpec = tween(700)) togetherWith fadeOut(animationSpec = tween(700))

@Serializable
internal data object MainRoute : NavKey

@Serializable
internal data object LoginRoute : NavKey

@Serializable
internal data object NetworkSettingsRoute : NavKey

@Serializable
internal data object FeedbackRoute : NavKey

@Serializable
internal data object FeedbackSurveyRoute : NavKey

@Serializable
internal data object AboutRoute : NavKey

@Serializable
internal data object UserAgreementRoute : NavKey

@Serializable
internal data object ProfileDetailRoute : NavKey

// Navigation 3 uses the route class names to restore saved back stacks.
@Serializable
internal data object GradeQueryRoute : NavKey

@Serializable
internal data class GradeDetailRoute(val grade: GradeRecord) : NavKey

private enum class AppTab(@get:StringRes val titleRes: Int, val icon: ImageVector) {
    Overview(R.string.tab_overview, Icons.Outlined.Home),
    Schedule(R.string.tab_schedule, Icons.Outlined.DateRange),
    Features(R.string.tab_features, Icons.Outlined.Build),
    Profile(R.string.tab_profile, Icons.Outlined.Person),
}

@Composable
internal fun CSUSTPlanetApp(
    auth: AuthRepository,
    connectionMode: ConnectionMode,
    preferences: UserPreferencesRepository,
    gradeRepository: GradeRepository,
    profileRepository: ProfileRepository,
    licensesRepository: OpenSourceLicensesRepository,
    courseScheduleRepository: CourseScheduleRepository,
    scheduleEventRepository: ScheduleEventRepository,
    examScheduleRepository: ExamScheduleRepository,
    electricityRepository: ElectricityRepository,
    chaoxingAssignmentsRepository: ChaoxingAssignmentsRepository,
    moocRepository: MoocRepository,
    schoolCalendarRepository: SchoolCalendarRepository,
    announcementRepository: AnnouncementRepository,
    overviewSettingsRepository: OverviewSettingsRepository,
    classroomRepository: ClassroomRepository,
    physicsRepository: PhysicsRepository,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    themeSaveFailed: Boolean,
    onThemeSaveErrorShown: () -> Unit,
) {
    val authState = auth.state.collectAsStateWithLifecycle()
    val backStack = rememberNavBackStack(MainRoute)
    val goBack = {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        Unit
    }
    val closeLogin = {
        if (backStack.lastOrNull() == LoginRoute) goBack()
    }

    LaunchedEffect(authState.value.account, backStack.lastOrNull()) {
        if (authState.value.account != null) closeLogin()
    }

    NavDisplay(
        backStack = backStack,
        modifier = Modifier.fillMaxSize(),
        onBack = goBack,
        transitionSpec = { navigationFadeTransition() },
        popTransitionSpec = { navigationFadeTransition() },
        predictivePopTransitionSpec = { navigationFadeTransition() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<MainRoute> {
                MainScreen(
                    authState = authState.value,
                    announcementRepository = announcementRepository,
                    overviewSettingsRepository = overviewSettingsRepository,
                    courseScheduleRepository = courseScheduleRepository,
                    scheduleEventRepository = scheduleEventRepository,
                    gradeRepository = gradeRepository,
                    electricityRepository = electricityRepository,
                    moocRepository = moocRepository,
                    chaoxingAssignmentsRepository = chaoxingAssignmentsRepository,
                    examScheduleRepository = examScheduleRepository,
                    onOpenLogin = {
                        if (backStack.lastOrNull() == MainRoute) backStack.add(LoginRoute)
                    },
                    onOpenFeature = { route ->
                        if (backStack.lastOrNull() == MainRoute) backStack.add(route)
                    },
                    onSignOut = auth::signOut,
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    themeSaveFailed = themeSaveFailed,
                    onThemeSaveErrorShown = onThemeSaveErrorShown,
                )
            }
            announcementEntry(announcementRepository, goBack)
            overviewSettingsEntry(overviewSettingsRepository, goBack)
            entry<LoginRoute> {
                LoginScreen(
                    state = authState.value,
                    model = viewModel { LoginViewModel(auth) },
                    connectionMode = connectionMode,
                    onBack = closeLogin,
                )
            }
            entry<NetworkSettingsRoute> {
                val model = viewModel { NetworkSettingsViewModel(preferences) }
                val state by model.state.collectAsStateWithLifecycle()
                NetworkSettingsScreen(state, goBack, model::setEnabled, model::clearError)
            }
            entry<FeedbackRoute> {
                FeedbackScreen(onBack = goBack, onOpenSurvey = {
                    if (backStack.lastOrNull() == FeedbackRoute) backStack.add(FeedbackSurveyRoute)
                })
            }
            entry<FeedbackSurveyRoute> { FeedbackSurveyScreen(onBack = goBack) }
            aboutEntries(licensesRepository, backStack, goBack)
            entry<UserAgreementRoute> { UserAgreementScreen(onBack = goBack) }
            entry<ProfileDetailRoute> {
                val model = viewModel { ProfileDetailViewModel(profileRepository) }
                val state by model.state.collectAsStateWithLifecycle()
                ProfileDetailScreen(state, goBack, model::refreshAll, { model.refreshSso() },
                    { model.refreshEducation() }, { model.refreshMooc() }, model::clearError)
            }
            gradeEntries(
                repository = gradeRepository,
                backStack = backStack,
                onBack = goBack,
            )
            courseScheduleEntries(repository = courseScheduleRepository, onBack = goBack, onOpen = { backStack.add(it) })
            electricityEntries(electricityRepository, goBack) { route -> backStack.add(route) }
            examScheduleEntry(repository = examScheduleRepository, onBack = goBack)
            examQueryEntry(onBack = goBack)
            campusMapEntry(onBack = goBack)
            webVpnConverterEntry(onBack = goBack)
            electricityRechargeEntry(auth, authState.value.account != null, connectionMode, goBack)
            evalEntry(auth, connectionMode, goBack)
            physicsEntries(physicsRepository, backStack, goBack)
            classroomEntry(classroomRepository, goBack)
            schoolCalendarEntries(schoolCalendarRepository, backStack, goBack)
            moocEntries(moocRepository, auth, connectionMode, backStack, goBack)
            chaoxingAssignmentsEntries(chaoxingAssignmentsRepository, auth, backStack, goBack)
        },
    )
    val reloginCaptcha by auth.reloginCaptcha.collectAsStateWithLifecycle()
    reloginCaptcha?.let { state ->
        ReloginCaptchaDialog(
            state = state,
            onSubmit = auth::submitReloginCaptcha,
            onRefresh = auth::refreshReloginCaptcha,
            onDismiss = auth::dismissReloginCaptcha,
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun MainScreen(
    authState: AuthState,
    announcementRepository: AnnouncementRepository,
    overviewSettingsRepository: OverviewSettingsRepository,
    courseScheduleRepository: CourseScheduleRepository,
    scheduleEventRepository: ScheduleEventRepository,
    gradeRepository: GradeRepository,
    electricityRepository: ElectricityRepository,
    moocRepository: MoocRepository,
    chaoxingAssignmentsRepository: ChaoxingAssignmentsRepository,
    examScheduleRepository: ExamScheduleRepository,
    onOpenLogin: () -> Unit,
    onOpenFeature: (NavKey) -> Unit,
    onSignOut: () -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    themeSaveFailed: Boolean,
    onThemeSaveErrorShown: () -> Unit,
) {
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.Overview) }
    val overviewState = if (selectedTab == AppTab.Overview) {
        val model = viewModel { OverviewViewModel(courseScheduleRepository) }
        val state by model.state.collectAsStateWithLifecycle()
        state
    } else null
    val unreadAnnouncements by remember(announcementRepository) {
        combine(announcementRepository.announcements, announcementRepository.readIds) { announcements, ids ->
            announcements.orEmpty().count { it.id !in ids }
        }
    }.collectAsStateWithLifecycle(initialValue = 0)
    val screenState = rememberSaveableStateHolder()
    val snackbarHostState = remember { SnackbarHostState() }
    SnackbarMessage(
        hostState = snackbarHostState,
        messageRes = R.string.profile_theme_save_error.takeIf { themeSaveFailed },
        onMessageShown = onThemeSaveErrorShown,
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (selectedTab == AppTab.Overview || selectedTab == AppTab.Features || selectedTab == AppTab.Profile) {
                TopAppBar(title = {
                    AppBarTitle(stringResource(selectedTab.titleRes), overviewState?.let { overviewSubtitle(it) })
                }, actions = {
                    if (selectedTab == AppTab.Overview) {
                        IconButton(onClick = { onOpenFeature(OverviewSettingsRoute) }) {
                            Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.overview_settings_title))
                        }
                    }
                })
            }
        },
        bottomBar = {
            NavigationBar {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = tab == selectedTab,
                        onClick = { selectedTab = tab },
                        icon = {
                            BadgedBox(badge = {
                                if (tab == AppTab.Overview && unreadAnnouncements > 0) {
                                    Badge { Text(unreadAnnouncements.toString()) }
                                }
                            }) { Icon(tab.icon, contentDescription = null) }
                        },
                        label = { Text(stringResource(tab.titleRes)) },
                    )
                }
            }
        },
    ) { contentPadding ->
        val pageModifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .consumeWindowInsets(contentPadding)
        screenState.SaveableStateProvider(selectedTab.name) {
            when (selectedTab) {
                AppTab.Features -> FeaturesScreen(onOpenFeature = onOpenFeature, modifier = pageModifier)
                AppTab.Profile -> ProfileScreen(
                    authState = authState,
                    onOpenLogin = onOpenLogin,
                    onOpenDetails = { onOpenFeature(ProfileDetailRoute) },
                    onOpenNetwork = { onOpenFeature(NetworkSettingsRoute) },
                    onOpenFeedback = { onOpenFeature(FeedbackRoute) },
                    onOpenAgreement = { onOpenFeature(UserAgreementRoute) },
                    onOpenAbout = { onOpenFeature(AboutRoute) },
                    onSignOut = onSignOut,
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    modifier = pageModifier,
                )
                AppTab.Overview -> {
                    if (overviewState != null) {
                        OverviewRoute(
                            state = overviewState,
                            announcementRepository = announcementRepository,
                            overviewSettingsRepository = overviewSettingsRepository,
                            onOpenAnnouncements = { onOpenFeature(AnnouncementRoute) },
                            gradeRepository = gradeRepository,
                            electricityRepository = electricityRepository,
                            moocRepository = moocRepository,
                            chaoxingRepository = chaoxingAssignmentsRepository,
                            examRepository = examScheduleRepository,
                            snackbarHostState = snackbarHostState,
                            onOpenSchedule = { onOpenFeature(CourseScheduleRoute) },
                            onOpenGrades = { onOpenFeature(GradeQueryRoute) },
                            onOpenDorm = { id -> onOpenFeature(if (id == null) ElectricityRoute else DormDetailRoute(id)) },
                            onOpenAssignments = { onOpenFeature(AssignmentsRoute) },
                            onOpenChaoxing = { onOpenFeature(ChaoxingAssignmentsRoute) },
                            onOpenExams = { onOpenFeature(ExamScheduleRoute) },
                            modifier = pageModifier,
                        )
                    }
                }
                AppTab.Schedule -> ScheduleRoute(
                    repository = scheduleEventRepository,
                    modifier = pageModifier,
                )
            }
        }
    }
}
