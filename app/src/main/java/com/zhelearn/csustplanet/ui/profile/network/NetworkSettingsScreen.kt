package com.zhelearn.csustplanet.ui.profile.network

import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.SnackbarMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NetworkSettingsScreen(state: NetworkSettingsState, activeWebVpn: Boolean, onBack: () -> Unit,
    onSetEnabled: (Boolean) -> Unit, onErrorShown: () -> Unit) {
    var showGuide by rememberSaveable { mutableStateOf(false) }
    var confirmDisable by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    SnackbarMessage(snackbar, R.string.network_save_error.takeIf { state.saveFailed }, onErrorShown)
    if (showGuide) {
        val sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
        ModalBottomSheet(onDismissRequest = { showGuide = false }, sheetState = sheetState) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.network_enable_title), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.network_guide_description))
                Text(stringResource(R.string.network_guide_use))
                Text(stringResource(R.string.network_guide_restart), color = MaterialTheme.colorScheme.error)
                Button(onClick = { showGuide = false; onSetEnabled(true) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.network_enable))
                }
                TextButton(onClick = { showGuide = false }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.auth_cancel)) }
            }
        }
    }
    if (confirmDisable) {
        AlertDialog(onDismissRequest = { confirmDisable = false }, title = { Text(stringResource(R.string.network_disable_title)) },
            text = { Text(stringResource(R.string.network_disable_message)) },
            confirmButton = { TextButton(onClick = { confirmDisable = false; onSetEnabled(false) }) { Text(stringResource(R.string.network_disable)) } },
            dismissButton = { TextButton(onClick = { confirmDisable = false }) { Text(stringResource(R.string.auth_cancel)) } })
    }
    Scaffold(topBar = { PageTopAppBar(stringResource(R.string.profile_network), onBack) }, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.network_section), Modifier.padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleMedium)
            val canChange = !state.loading && !state.saving
            val toggle = { if (state.enabled) confirmDisable = true else showGuide = true }
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(Modifier.fillMaxWidth().toggleable(value = state.enabled, enabled = canChange, role = Role.Switch, onValueChange = { toggle() }).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.network_switch), Modifier.weight(1f))
                    Switch(checked = state.enabled, onCheckedChange = null, enabled = canChange)
                }
            }
            Text(stringResource(R.string.network_description), Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!state.loading && state.enabled != activeWebVpn) {
                Text(stringResource(R.string.network_pending_restart), Modifier.padding(horizontal = 4.dp),
                    color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
