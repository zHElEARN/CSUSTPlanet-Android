package com.zhelearn.csustplanet.ui.features.campusmap

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
internal data object CampusMapRoute : NavKey

internal fun EntryProviderScope<NavKey>.campusMapEntry(onBack: () -> Unit) {
    entry<CampusMapRoute> { CampusMapScreen(onBack) }
}
