package com.zhelearn.csustplanet.ui.features.eval

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustkit.ConnectionMode
import com.zhelearn.csustplanet.data.auth.AuthRepository
import kotlinx.serialization.Serializable

@Serializable internal data object EvalRoute : NavKey

internal fun EntryProviderScope<NavKey>.evalEntry(auth: AuthRepository, mode: ConnectionMode, onBack: () -> Unit) {
    entry<EvalRoute> {
        val model = viewModel { EvalViewModel() }
        val state by model.state.collectAsStateWithLifecycle()
        EvalScreen(state, model, mode, auth::exportCookies, onBack)
    }
}
