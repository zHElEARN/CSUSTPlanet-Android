package com.zhelearn.csustplanet

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.zhelearn.csustplanet.data.ThemeMode
import com.zhelearn.csustplanet.data.grades.GradeRecord
import com.zhelearn.csustplanet.data.grades.GradeRepository
import com.zhelearn.csustplanet.ui.auth.AuthAction
import com.zhelearn.csustplanet.ui.auth.AuthUiState
import com.zhelearn.csustplanet.ui.auth.AuthViewModel
import com.zhelearn.csustplanet.ui.auth.LoginScreen
import com.zhelearn.csustplanet.ui.features.FeaturesScreen
import com.zhelearn.csustplanet.ui.features.grades.GradeDetailScreen
import com.zhelearn.csustplanet.ui.features.grades.GradeDetailUiState
import com.zhelearn.csustplanet.ui.features.grades.GradeDetailViewModel
import com.zhelearn.csustplanet.ui.features.grades.GradeQueryScreen
import com.zhelearn.csustplanet.ui.features.grades.GradeQueryViewModel
import com.zhelearn.csustplanet.ui.profile.ProfileScreen
import kotlinx.serialization.Serializable

@Serializable
internal data object MainRoute : NavKey

@Serializable
internal data object LoginRoute : NavKey

@Serializable
internal data object GradeQueryRoute : NavKey

@Serializable
internal data class GradeDetailRoute(val username: String, val grade: GradeRecord) : NavKey

private enum class AppTab(@get:StringRes val titleRes: Int, val icon: ImageVector) {
    Overview(R.string.tab_overview, Icons.Outlined.Home),
    Schedule(R.string.tab_schedule, Icons.Outlined.DateRange),
    Features(R.string.tab_features, Icons.Outlined.Build),
    Profile(R.string.tab_profile, Icons.Outlined.Person),
}

@Composable
internal fun CSUSTPlanetApp(
    authViewModel: AuthViewModel,
    gradeRepository: GradeRepository,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    themeSaveFailed: Boolean,
    onThemeSaveErrorShown: () -> Unit,
) {
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val backStack = rememberNavBackStack(MainRoute)
    val goBack = {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        Unit
    }
    val closeLogin = {
        if (backStack.lastOrNull() == LoginRoute) goBack()
    }

    LaunchedEffect(authState.account, backStack.lastOrNull()) {
        if (authState.account != null) closeLogin()
    }

    NavDisplay(
        backStack = backStack,
        modifier = Modifier.fillMaxSize(),
        onBack = goBack,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<MainRoute> {
                MainScreen(
                    authState = authState,
                    onOpenLogin = {
                        if (backStack.lastOrNull() == MainRoute) backStack.add(LoginRoute)
                    },
                    onOpenGradeQuery = {
                        if (backStack.lastOrNull() == MainRoute) backStack.add(GradeQueryRoute)
                    },
                    onRestoreSession = authViewModel::restore,
                    onSignOut = authViewModel::signOut,
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    themeSaveFailed = themeSaveFailed,
                    onThemeSaveErrorShown = onThemeSaveErrorShown,
                )
            }
            entry<LoginRoute> {
                LoginScreen(
                    state = authState,
                    onBack = closeLogin,
                    onSignIn = authViewModel::signIn,
                    onSubmitCaptcha = authViewModel::submitCaptcha,
                    onRefreshCaptcha = authViewModel::refreshCaptcha,
                    onUseAnotherAccount = authViewModel::resetLogin,
                )
            }
            entry<GradeQueryRoute> {
                val username = authState.account?.username
                val grades: GradeQueryViewModel = viewModel { GradeQueryViewModel(gradeRepository, username) }
                val gradeState by grades.uiState.collectAsStateWithLifecycle()
                LaunchedEffect(username) { grades.loadFor(username) }
                GradeQueryScreen(
                    state = gradeState,
                    authState = authState,
                    onBack = goBack,
                    onRefresh = grades::refresh,
                    onExport = grades::exportGrades,
                    onErrorShown = grades::clearError,
                    onExportMessageShown = grades::clearExportMessage,
                    onSearchTextChange = grades::setSearchText,
                    onStartSelection = grades::startSelection,
                    onCancelSelection = grades::cancelSelection,
                    onSelectAll = grades::selectAll,
                    onClearSelection = grades::clearSelection,
                    onToggleSelection = grades::toggleSelection,
                    onSignIn = {
                        if (backStack.lastOrNull() == GradeQueryRoute) {
                            if (gradeState.requiresSignIn) {
                                authViewModel.requireSignIn(grades.prepareSignIn())
                            }
                            backStack.add(LoginRoute)
                        }
                    },
                    onOpenGrade = { grade ->
                        if (username != null && backStack.lastOrNull() == GradeQueryRoute) {
                            backStack.add(GradeDetailRoute(username, grade))
                        }
                    },
                )
            }
            entry<GradeDetailRoute> { route ->
                val grade = route.grade.takeIf { authState.account?.username == route.username }
                val detail: GradeDetailViewModel? = grade?.detailSource?.let { source ->
                    viewModel { GradeDetailViewModel(gradeRepository, source.url) }
                }
                val state = detail?.uiState?.collectAsStateWithLifecycle()?.value
                GradeDetailScreen(
                    grade = grade,
                    state = state ?: GradeDetailUiState(),
                    isRestoring = authState.action == AuthAction.Restore,
                    onBack = goBack,
                    onRefresh = { detail?.refresh() },
                    onErrorShown = { detail?.clearError() },
                )
            }
        },
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun MainScreen(
    authState: AuthUiState,
    onOpenLogin: () -> Unit,
    onOpenGradeQuery: () -> Unit,
    onRestoreSession: () -> Unit,
    onSignOut: () -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    themeSaveFailed: Boolean,
    onThemeSaveErrorShown: () -> Unit,
) {
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.Overview) }
    val screenState = rememberSaveableStateHolder()
    val snackbarHostState = remember { SnackbarHostState() }
    val themeSaveError = stringResource(R.string.profile_theme_save_error)

    LaunchedEffect(themeSaveFailed, themeSaveError) {
        if (themeSaveFailed) {
            snackbarHostState.showSnackbar(themeSaveError)
            onThemeSaveErrorShown()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (selectedTab == AppTab.Features || selectedTab == AppTab.Profile) {
                TopAppBar(title = { Text(stringResource(selectedTab.titleRes)) })
            }
        },
        bottomBar = {
            NavigationBar {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = tab == selectedTab,
                        onClick = { selectedTab = tab },
                        icon = { Icon(tab.icon, contentDescription = null) },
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
                AppTab.Features -> FeaturesScreen(onOpenGradeQuery = onOpenGradeQuery, modifier = pageModifier)
                AppTab.Profile -> ProfileScreen(
                    authState = authState,
                    onOpenLogin = onOpenLogin,
                    onRestoreSession = onRestoreSession,
                    onSignOut = onSignOut,
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    modifier = pageModifier,
                )
                AppTab.Overview, AppTab.Schedule -> Box(pageModifier, contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(selectedTab.titleRes),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                }
            }
        }
    }
}
