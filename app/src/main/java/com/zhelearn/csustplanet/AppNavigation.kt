package com.zhelearn.csustplanet

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.serialization.NavKeySerializer
import com.zhelearn.csustplanet.ui.features.electricity.DormDetailRoute
import com.zhelearn.csustplanet.ui.features.electricity.ElectricityRoute
import com.zhelearn.csustplanet.ui.features.featureGroups
import kotlinx.serialization.Serializable

internal enum class AppTab(@get:StringRes val titleRes: Int, val icon: ImageVector) {
    Overview(R.string.tab_overview, Icons.Outlined.Home),
    Schedule(R.string.tab_schedule, Icons.Outlined.DateRange),
    Features(R.string.tab_features, Icons.Outlined.Build),
    Profile(R.string.tab_profile, Icons.Outlined.Person),
}

@Serializable
internal data class MainTabRoute(val tab: AppTab) : NavKey

private val overviewRoot = MainTabRoute(AppTab.Overview)
private val featuresRoot = MainTabRoute(AppTab.Features)
private val featureRoots = featureGroups.flatMap { group -> group.entries.mapNotNull { it.route } }.toSet()
private val appRoots = AppTab.entries.map(::MainTabRoute) + featureRoots

@Composable
internal fun rememberAppNavigationState(): AppNavigationState {
    val selectedRoot = rememberSerializable(stateSerializer = NavKeySerializer<NavKey>()) {
        mutableStateOf<NavKey>(overviewRoot)
    }
    val compactParent = rememberSaveable { mutableStateOf(AppTab.Features) }
    val compactDormShortcut = rememberSaveable { mutableStateOf(false) }
    val backStacks = appRoots.associateWith { root ->
        key(root.toString()) { rememberNavBackStack(root) }
    }
    return remember { AppNavigationState(selectedRoot, compactParent, compactDormShortcut, backStacks) }
}

internal class AppNavigationState(
    selectedRoot: MutableState<NavKey>,
    compactParent: MutableState<AppTab>,
    compactDormShortcut: MutableState<Boolean>,
    val backStacks: Map<NavKey, NavBackStack<NavKey>>,
) {
    private var selectedRoot by selectedRoot
    private var compactParent by compactParent
    private var compactDormShortcut by compactDormShortcut

    fun activeRoot(useDrawer: Boolean): NavKey =
        if (useDrawer && selectedRoot == featuresRoot) overviewRoot else selectedRoot

    fun onLayoutChanged(useDrawer: Boolean) {
        if (useDrawer) {
            selectedRoot = activeRoot(useDrawer)
            compactParent = AppTab.Features
            compactDormShortcut = false
        }
    }

    fun selectRoot(root: NavKey) {
        val stack = backStacks.getValue(root)
        if (stack.isEmpty()) stack.add(root)
        selectedRoot = root
    }

    fun openFromMain(origin: MainTabRoute, route: NavKey, useDrawer: Boolean) {
        val originStack = backStacks.getValue(origin)
        if (activeRoot(useDrawer) != origin || originStack.lastOrNull() != origin) return

        val feature = when (route) {
            is DormDetailRoute -> ElectricityRoute
            in featureRoots -> route
            else -> null
        }
        if (feature == null) {
            originStack.add(route)
            return
        }

        val stack = backStacks.getValue(feature)
        if (stack.size > 1) stack.subList(1, stack.size).clear()
        if (stack.isEmpty()) stack.add(feature)
        if (route != feature) stack.add(route)
        compactParent = if (useDrawer) AppTab.Features else origin.tab
        compactDormShortcut = !useDrawer && route is DormDetailRoute
        selectedRoot = feature
    }

    fun parentRoot(root: NavKey, useDrawer: Boolean): NavKey? = when {
        useDrawer && root != overviewRoot -> overviewRoot
        !useDrawer && root in featureRoots -> MainTabRoute(compactParent)
        else -> null
    }

    fun firstVisibleIndex(root: NavKey, useDrawer: Boolean): Int =
        // The overview shortcut opens a dorm directly in the compact layout.
        if (!useDrawer && compactDormShortcut && root == ElectricityRoute) 1 else 0

    fun goBack(root: NavKey, useDrawer: Boolean) {
        if (root != activeRoot(useDrawer)) return
        val stack = backStacks.getValue(root)
        if (stack.lastIndex > firstVisibleIndex(root, useDrawer)) {
            stack.removeAt(stack.lastIndex)
        } else {
            val parent = parentRoot(root, useDrawer) ?: return
            if (!useDrawer) {
                stack.clear()
                compactDormShortcut = false
            }
            selectRoot(parent)
        }
    }
}
