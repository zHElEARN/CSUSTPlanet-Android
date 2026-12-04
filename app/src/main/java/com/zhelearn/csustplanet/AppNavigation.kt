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
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.serialization.NavKeySerializer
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

internal interface FeatureChildRoute : NavKey {
    val featureRoot: NavKey
}

private val overviewRoot = MainTabRoute(AppTab.Overview)
private val featuresRoot = MainTabRoute(AppTab.Features)
private val featureRoots = featureGroups.flatMap { group -> group.entries.mapNotNull { it.route } }.toSet()
private val appRoots = AppTab.entries.map(::MainTabRoute) + featureRoots

@Composable
internal fun rememberAppNavigationState(): AppNavigationState {
    val selectedRoot = rememberSerializable(stateSerializer = NavKeySerializer<NavKey>()) {
        mutableStateOf<NavKey>(overviewRoot)
    }
    val backStacks = appRoots.associateWith { root ->
        key(root.toString()) { rememberNavBackStack(root) }
    }
    return remember { AppNavigationState(selectedRoot, backStacks) }
}

internal class AppNavigationState(
    selectedRoot: MutableState<NavKey>,
    val backStacks: Map<NavKey, NavBackStack<NavKey>>,
) {
    private var selectedRoot by selectedRoot

    fun activeRoot(useDrawer: Boolean): NavKey =
        if (useDrawer && selectedRoot == featuresRoot) overviewRoot else selectedRoot

    fun onLayoutChanged(useDrawer: Boolean) {
        selectedRoot = activeRoot(useDrawer)
    }

    fun selectRoot(root: NavKey) {
        val stack = backStacks.getValue(root)
        if (stack.isEmpty()) stack.add(root)
        selectedRoot = root
    }

    fun openFromMain(origin: MainTabRoute, route: NavKey, useDrawer: Boolean) {
        val originStack = backStacks.getValue(origin)
        if (activeRoot(useDrawer) != origin || originStack.lastOrNull() != origin) return
        // On compact screens, overview cards drill down within the overview stack.
        if (!useDrawer && origin.tab == AppTab.Overview && featureRootFor(route) != null) {
            originStack.add(route)
            return
        }
        if (!openFeature(route)) originStack.add(route)
    }

    private fun featureRootFor(route: NavKey): NavKey? {
        val root = (route as? FeatureChildRoute)?.featureRoot ?: route
        return root.takeIf { it in featureRoots }
    }

    fun openFeature(route: NavKey): Boolean {
        val featureRoot = featureRootFor(route) ?: return false

        val stack = backStacks.getValue(featureRoot)
        stack.clear()
        stack.add(route)
        selectRoot(featureRoot)
        return true
    }

    fun parentRoot(root: NavKey, useDrawer: Boolean): NavKey? = when {
        useDrawer && root != overviewRoot -> overviewRoot
        !useDrawer && root in featureRoots -> featuresRoot
        else -> null
    }

    fun backStackForDisplay(root: NavKey, useDrawer: Boolean): List<NavKey> {
        val stack = backStacks.getValue(root)
        // A direct path can start at a detail. Wide layouts also show the feature's root.
        return if (useDrawer && root in featureRoots && stack.isNotEmpty() && stack.first() != root) {
            listOf(root) + stack
        } else {
            stack
        }
    }

    fun goBack(root: NavKey, useDrawer: Boolean) {
        if (root != activeRoot(useDrawer)) return
        val stack = backStacks.getValue(root)
        if (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
        } else if (useDrawer && root in featureRoots && stack.size == 1 && stack[0] != root) {
            stack[0] = root
        } else {
            val parent = parentRoot(root, useDrawer) ?: return
            if (!useDrawer) stack.clear()
            selectRoot(parent)
        }
    }
}
