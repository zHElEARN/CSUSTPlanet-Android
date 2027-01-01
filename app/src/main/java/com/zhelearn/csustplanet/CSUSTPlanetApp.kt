package com.zhelearn.csustplanet

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.window.core.layout.WindowSizeClass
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
import com.zhelearn.csustplanet.data.calendar.SystemCalendarExporter
import com.zhelearn.csustplanet.data.campusmap.CampusMapRepository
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
import com.zhelearn.csustplanet.data.notification.CourseLiveUpdateCoordinator
import com.zhelearn.csustplanet.data.notification.ScheduleNotificationCoordinator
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
import com.zhelearn.csustplanet.data.contributors.ContributorsRepository
import com.zhelearn.csustplanet.data.licenses.OpenSourceLicensesRepository
import com.zhelearn.csustplanet.ui.appupdate.AppUpdateState
import com.zhelearn.csustplanet.ui.auth.LoginHelpScreen
import com.zhelearn.csustplanet.ui.auth.LoginScreen
import com.zhelearn.csustplanet.ui.auth.LoginViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zhelearn.csustplanet.ui.auth.ReloginCaptchaDialog
import com.zhelearn.csustplanet.ui.components.SnackbarMessage
import com.zhelearn.csustplanet.ui.components.AppBarTitle
import com.zhelearn.csustplanet.ui.components.AppNavigationDrawer
import com.zhelearn.csustplanet.ui.components.LocalPageBackButtonVisible
import com.zhelearn.csustplanet.ui.features.FeaturesScreen
import com.zhelearn.csustplanet.ui.features.campusmap.campusMapEntries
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
import com.zhelearn.csustplanet.ui.profile.notification.notificationEntries
import com.zhelearn.csustplanet.ui.profile.aboutEntries
import com.zhelearn.csustplanet.ui.profile.UserAgreementScreen
import com.zhelearn.csustplanet.ui.profile.FeedbackScreen
import com.zhelearn.csustplanet.ui.profile.FeedbackSurveyScreen
import com.zhelearn.csustplanet.ui.profile.ProfileScreen
import com.zhelearn.csustplanet.ui.profile.ProfileDetailScreen
import com.zhelearn.csustplanet.ui.profile.ProfileDetailViewModel
import kotlinx.serialization.Serializable
import kotlinx.coroutines.flow.combine

// 全 App 统一的一条淡入淡出：退出比进入更快，缩短两页同时半透明的“重影期”。
private fun navigationTransition(): ContentTransform =
    fadeIn(animationSpec = tween(240, easing = LinearOutSlowInEasing)) togetherWith
        fadeOut(animationSpec = tween(150, easing = FastOutLinearInEasing))

@Serializable
internal data object LoginRoute : NavKey

@Serializable
internal data object LoginHelpRoute : NavKey

@Serializable
internal data object NetworkSettingsRoute : NavKey

@Serializable
internal data object NotificationSettingsRoute : NavKey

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

@Composable
internal fun CSUSTPlanetApp(
    auth: AuthRepository,
    connectionMode: ConnectionMode,
    preferences: UserPreferencesRepository,
    gradeRepository: GradeRepository,
    profileRepository: ProfileRepository,
    licensesRepository: OpenSourceLicensesRepository,
    contributorsRepository: ContributorsRepository,
    courseScheduleRepository: CourseScheduleRepository,
    scheduleEventRepository: ScheduleEventRepository,
    scheduleNotificationCoordinator: ScheduleNotificationCoordinator,
    courseLiveUpdateCoordinator: CourseLiveUpdateCoordinator,
    examScheduleRepository: ExamScheduleRepository,
    electricityRepository: ElectricityRepository,
    chaoxingAssignmentsRepository: ChaoxingAssignmentsRepository,
    moocRepository: MoocRepository,
    schoolCalendarRepository: SchoolCalendarRepository,
    systemCalendarExporter: SystemCalendarExporter,
    campusMapRepository: CampusMapRepository,
    announcementRepository: AnnouncementRepository,
    overviewSettingsRepository: OverviewSettingsRepository,
    classroomRepository: ClassroomRepository,
    physicsRepository: PhysicsRepository,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    themeSaveFailed: Boolean,
    onThemeSaveErrorShown: () -> Unit,
    appUpdateState: AppUpdateState,
    onCheckAppUpdate: () -> Unit,
    onAppUpdateUpToDateNoticeShown: () -> Unit,
    widgetDestination: NavKey?,
    onWidgetDestinationOpened: () -> Unit,
) {
    val authState by auth.state.collectAsStateWithLifecycle()
    val useDrawer = currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)
    val drawerVisible by rememberUpdatedState(useDrawer)
    val navigation = rememberAppNavigationState()
    val activeRoot = navigation.activeRoot(useDrawer)
    val drawerListState = rememberLazyListState()
    val unreadAnnouncements by remember(announcementRepository) {
        combine(announcementRepository.announcements, announcementRepository.readIds) { announcements, ids ->
            announcements.orEmpty().count { it.id !in ids }
        }
    }.collectAsStateWithLifecycle(initialValue = 0)
    val snackbarHostState = remember { SnackbarHostState() }
    SnackbarMessage(
        hostState = snackbarHostState,
        messageRes = R.string.profile_theme_save_error.takeIf { themeSaveFailed },
        onMessageShown = onThemeSaveErrorShown,
    )
    SnackbarMessage(
        hostState = snackbarHostState,
        message = stringResource(R.string.app_update_up_to_date, BuildConfig.VERSION_NAME)
            .takeIf { appUpdateState.upToDateNotice },
        onMessageShown = onAppUpdateUpToDateNoticeShown,
    )

    LaunchedEffect(useDrawer) { navigation.onLayoutChanged(useDrawer) }
    LaunchedEffect(widgetDestination) {
        if (widgetDestination == null) return@LaunchedEffect
        val opened = if (widgetDestination is MainTabRoute) {
            navigation.selectRoot(widgetDestination)
            true
        } else {
            navigation.openFeature(widgetDestination)
        }
        if (opened) onWidgetDestinationOpened()
    }
    val profileStack = navigation.backStacks.getValue(MainTabRoute(AppTab.Profile))
    LaunchedEffect(authState.account, profileStack.lastOrNull()) {
        if (authState.account != null && profileStack.lastOrNull() == LoginRoute) {
            profileStack.removeAt(profileStack.lastIndex)
        }
    }

    val mainContent by rememberUpdatedState<@Composable (MainTabRoute) -> Unit> { route ->
        MainScreen(
            selectedTab = route.tab,
            showBottomBar = !useDrawer,
            unreadAnnouncements = unreadAnnouncements,
            authState = authState,
            appUpdateState = appUpdateState,
            onCheckAppUpdate = onCheckAppUpdate,
            announcementRepository = announcementRepository,
            overviewSettingsRepository = overviewSettingsRepository,
            courseScheduleRepository = courseScheduleRepository,
            scheduleEventRepository = scheduleEventRepository,
            gradeRepository = gradeRepository,
            electricityRepository = electricityRepository,
            moocRepository = moocRepository,
            chaoxingAssignmentsRepository = chaoxingAssignmentsRepository,
            examScheduleRepository = examScheduleRepository,
            onSelectTab = { navigation.selectRoot(MainTabRoute(it)) },
            onOpenFeature = { navigation.openFromMain(route, it, drawerVisible) },
            onSignOut = auth::signOut,
            themeMode = themeMode,
            onThemeModeChange = onThemeModeChange,
            snackbarHostState = snackbarHostState,
        )
    }

    val decoratedEntries = navigation.backStacks.mapValues { (root, stack) ->
        key(root.toString()) {
            val provider = remember(
                navigation, auth, connectionMode, preferences, announcementRepository,
                overviewSettingsRepository, licensesRepository, contributorsRepository, profileRepository, gradeRepository,
                courseScheduleRepository, scheduleNotificationCoordinator, courseLiveUpdateCoordinator,
                electricityRepository,
                examScheduleRepository, physicsRepository, classroomRepository,
                schoolCalendarRepository, systemCalendarExporter, campusMapRepository, moocRepository, chaoxingAssignmentsRepository,
            ) {
                val goBack = { navigation.goBack(root, drawerVisible) }
                val provideEntry = entryProvider<NavKey> {
                    entry<MainTabRoute> { mainContent(it) }
                    announcementEntry(announcementRepository, goBack)
                    overviewSettingsEntry(overviewSettingsRepository, goBack)
                    entry<LoginRoute> {
                        LoginScreen(
                            state = authState,
                            model = viewModel { LoginViewModel(auth) },
                            connectionMode = connectionMode,
                            onBack = { if (stack.lastOrNull() == LoginRoute) goBack() },
                            onOpenHelp = { if (stack.lastOrNull() == LoginRoute) stack.add(LoginHelpRoute) },
                        )
                    }
                    entry<LoginHelpRoute> { LoginHelpScreen(onBack = goBack) }
                    entry<NetworkSettingsRoute> {
                        val model = viewModel { NetworkSettingsViewModel(preferences) }
                        val state by model.state.collectAsStateWithLifecycle()
                        NetworkSettingsScreen(state, goBack, model::setEnabled, model::clearError)
                    }
                    notificationEntries(scheduleNotificationCoordinator, courseLiveUpdateCoordinator, stack, goBack)
                    entry<FeedbackRoute> {
                        FeedbackScreen(onBack = goBack, onOpenSurvey = {
                            if (stack.lastOrNull() == FeedbackRoute) stack.add(FeedbackSurveyRoute)
                        })
                    }
                    entry<FeedbackSurveyRoute> { FeedbackSurveyScreen(onBack = goBack) }
                    aboutEntries(licensesRepository, contributorsRepository, stack, goBack)
                    entry<UserAgreementRoute> { UserAgreementScreen(onBack = goBack) }
                    entry<ProfileDetailRoute> {
                        val model = viewModel { ProfileDetailViewModel(profileRepository) }
                        val state by model.state.collectAsStateWithLifecycle()
                        ProfileDetailScreen(state, goBack, model::refreshAll, { model.refreshSso() },
                            { model.refreshEducation() }, { model.refreshMooc() }, model::clearError)
                    }
                    gradeEntries(gradeRepository, stack, goBack)
                    courseScheduleEntries(courseScheduleRepository, systemCalendarExporter, stack, goBack)
                    electricityEntries(electricityRepository, goBack) { stack.add(it) }
                    examScheduleEntry(examScheduleRepository, systemCalendarExporter, goBack)
                    examQueryEntry(goBack)
                    campusMapEntries(campusMapRepository, stack, goBack)
                    webVpnConverterEntry(goBack)
                    electricityRechargeEntry(auth, { authState.account != null }, connectionMode, goBack)
                    evalEntry(auth, connectionMode, goBack)
                    physicsEntries(physicsRepository, systemCalendarExporter, stack, goBack)
                    classroomEntry(classroomRepository, courseScheduleRepository, goBack)
                    schoolCalendarEntries(schoolCalendarRepository, stack, goBack)
                    moocEntries(moocRepository, auth, connectionMode, stack, goBack)
                    chaoxingAssignmentsEntries(chaoxingAssignmentsRepository, auth, stack, goBack)
                }
                val appEntryProvider: (NavKey) -> NavEntry<NavKey> = { route ->
                    val entry = provideEntry(route)
                    val isFeatureRoot = route == root && root !is MainTabRoute
                    // A detail such as physics login can be opened from more than one tab.
                    NavEntry(key = route, contentKey = "$root/${entry.contentKey}", metadata = entry.metadata) {
                        val showBackButton = !isFeatureRoot || !drawerVisible
                        CompositionLocalProvider(LocalPageBackButtonVisible provides showBackButton) {
                            entry.Content()
                        }
                    }
                }
                appEntryProvider
            }
            rememberDecoratedNavEntries(
                backStack = navigation.backStackForDisplay(root, useDrawer),
                entryDecorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
                entryProvider = provider,
            )
        }
    }
    val parentRoot = navigation.parentRoot(activeRoot, useDrawer)
    val entries = decoratedEntries[parentRoot].orEmpty() + decoratedEntries.getValue(activeRoot)

    PermanentNavigationDrawer(
        drawerContent = {
            if (useDrawer) AppNavigationDrawer(activeRoot, unreadAnnouncements, navigation::selectRoot, drawerListState)
        },
    ) {
        NavDisplay(
            entries = entries,
            modifier = Modifier.fillMaxSize(),
            onBack = { navigation.goBack(activeRoot, useDrawer) },
            transitionSpec = { navigationTransition() },
            popTransitionSpec = { navigationTransition() },
            predictivePopTransitionSpec = { navigationTransition() },
        )
    }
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
private fun MainScreen(
    selectedTab: AppTab,
    showBottomBar: Boolean,
    unreadAnnouncements: Int,
    authState: AuthState,
    appUpdateState: AppUpdateState,
    onCheckAppUpdate: () -> Unit,
    announcementRepository: AnnouncementRepository,
    overviewSettingsRepository: OverviewSettingsRepository,
    courseScheduleRepository: CourseScheduleRepository,
    scheduleEventRepository: ScheduleEventRepository,
    gradeRepository: GradeRepository,
    electricityRepository: ElectricityRepository,
    moocRepository: MoocRepository,
    chaoxingAssignmentsRepository: ChaoxingAssignmentsRepository,
    examScheduleRepository: ExamScheduleRepository,
    onSelectTab: (AppTab) -> Unit,
    onOpenFeature: (NavKey) -> Unit,
    onSignOut: () -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    snackbarHostState: SnackbarHostState,
) {
    val overviewState = if (selectedTab == AppTab.Overview) {
        val model = viewModel { OverviewViewModel(courseScheduleRepository) }
        val state by model.state.collectAsStateWithLifecycle()
        state
    } else null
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
            if (showBottomBar) {
                NavigationBar {
                    AppTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = tab == selectedTab,
                            onClick = { onSelectTab(tab) },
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
            }
        },
    ) { contentPadding ->
        val pageModifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .consumeWindowInsets(contentPadding)
        when (selectedTab) {
            AppTab.Features -> FeaturesScreen(onOpenFeature = onOpenFeature, modifier = pageModifier)
            AppTab.Profile -> ProfileScreen(
                authState = authState,
                appUpdateState = appUpdateState,
                onCheckAppUpdate = onCheckAppUpdate,
                onOpenLogin = { onOpenFeature(LoginRoute) },
                onOpenDetails = { onOpenFeature(ProfileDetailRoute) },
                onOpenNetwork = { onOpenFeature(NetworkSettingsRoute) },
                onOpenNotifications = { onOpenFeature(NotificationSettingsRoute) },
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
