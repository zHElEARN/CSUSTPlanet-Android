package com.zhelearn.csustplanet.ui.profile.notification

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.NotificationSettingsRoute
import com.zhelearn.csustplanet.data.notification.ScheduleNotificationCoordinator
import kotlinx.serialization.Serializable

@Serializable
internal data object ScheduleNotificationSettingsRoute : NavKey

internal fun EntryProviderScope<NavKey>.notificationEntries(
    coordinator: ScheduleNotificationCoordinator,
    backStack: NavBackStack<NavKey>,
    onBack: () -> Unit,
) {
    entry<NotificationSettingsRoute> {
        val state by coordinator.state.collectAsStateWithLifecycle()
        NotificationSettingsScreen(
            state = state,
            onRefreshPermissions = coordinator::refreshPermissions,
            onMarkNotificationPermissionRequested = coordinator::markNotificationPermissionRequested,
            onOpenScheduleNotifications = {
                if (backStack.lastOrNull() == NotificationSettingsRoute) {
                    backStack.add(ScheduleNotificationSettingsRoute)
                }
            },
            onBack = onBack,
        )
    }
    entry<ScheduleNotificationSettingsRoute> {
        val state by coordinator.state.collectAsStateWithLifecycle()
        ScheduleNotificationSettingsScreen(
            state = state,
            onRefreshPermissions = coordinator::refreshPermissions,
            onMarkNotificationPermissionRequested = coordinator::markNotificationPermissionRequested,
            onSetEnabled = coordinator::setEnabledByUser,
            onSetRule = coordinator::setRule,
            onResetRules = coordinator::resetRules,
            onBack = onBack,
        )
    }
}
