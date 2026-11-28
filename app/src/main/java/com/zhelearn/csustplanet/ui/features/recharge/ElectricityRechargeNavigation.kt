package com.zhelearn.csustplanet.ui.features.recharge

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustkit.ConnectionMode
import com.zhelearn.csustplanet.data.auth.AuthRepository
import kotlinx.serialization.Serializable

@Serializable
internal data object ElectricityRechargeRoute : NavKey

internal fun EntryProviderScope<NavKey>.electricityRechargeEntry(
    auth: AuthRepository,
    isSignedIn: () -> Boolean,
    connectionMode: ConnectionMode,
    onBack: () -> Unit,
) {
    entry<ElectricityRechargeRoute> {
        ElectricityRechargeScreen(isSignedIn(), connectionMode, auth::exportCookies, onBack)
    }
}
