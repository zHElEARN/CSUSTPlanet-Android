package com.zhelearn.csustplanet.ui.features.webvpn

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
internal data object WebVpnConverterRoute : NavKey

internal fun EntryProviderScope<NavKey>.webVpnConverterEntry(onBack: () -> Unit) {
    entry<WebVpnConverterRoute> {
        val model = viewModel { WebVpnConverterViewModel() }
        val state by model.state.collectAsStateWithLifecycle()
        WebVpnConverterScreen(state, onBack, model::selectMode, model::setInput)
    }
}
