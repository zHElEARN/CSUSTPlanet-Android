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
import com.zhelearn.csustplanet.data.ThemeMode
import com.zhelearn.csustplanet.ui.features.FeaturesScreen
import com.zhelearn.csustplanet.ui.profile.ProfileScreen

private enum class AppTab(@get:StringRes val titleRes: Int, val icon: ImageVector) {
    Overview(R.string.tab_overview, Icons.Outlined.Home),
    Schedule(R.string.tab_schedule, Icons.Outlined.DateRange),
    Features(R.string.tab_features, Icons.Outlined.Build),
    Profile(R.string.tab_profile, Icons.Outlined.Person),
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun CSUSTPlanetApp(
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
                AppTab.Features -> FeaturesScreen(pageModifier)
                AppTab.Profile -> ProfileScreen(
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
