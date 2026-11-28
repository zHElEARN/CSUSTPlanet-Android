package com.zhelearn.csustplanet.ui.features.webvpn

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.SnackbarMessage
import com.zhelearn.csustplanet.ui.components.centeredContentWidth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WebVpnConverterScreen(state: WebVpnConverterState, onBack: () -> Unit,
    onSelectMode: (WebVpnMode) -> Unit, onInput: (String) -> Unit) {
    val context = LocalContext.current
    val clipboardLabel = stringResource(R.string.webvpn_converter_title)
    val snackbar = remember { SnackbarHostState() }
    var message by remember { mutableStateOf<Int?>(null) }
    SnackbarMessage(snackbar, message) { message = null }
    val convert = state.mode == WebVpnMode.Convert
    Scaffold(topBar = { PageTopAppBar(stringResource(R.string.webvpn_converter_title), onBack) },
        snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .centeredContentWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                WebVpnMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(selected = state.mode == mode, onClick = { onSelectMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index, WebVpnMode.entries.size)) {
                        Text(stringResource(if (mode == WebVpnMode.Convert) R.string.webvpn_convert else R.string.webvpn_restore))
                    }
                }
            }
            Text(stringResource(if (convert) R.string.webvpn_original_link else R.string.webvpn_vpn_link), style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(value = state.input, onValueChange = onInput, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(if (convert) R.string.webvpn_convert_hint else R.string.webvpn_restore_hint)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                trailingIcon = { if (state.input.isNotEmpty()) IconButton(onClick = { onInput("") }) {
                    Icon(Icons.Outlined.Clear, stringResource(R.string.webvpn_clear))
                } },
            )
            HorizontalDivider()
            Text(stringResource(if (convert) R.string.webvpn_vpn_link else R.string.webvpn_original_link), style = MaterialTheme.typography.titleMedium)
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                if (state.output.isEmpty()) {
                    Text(stringResource(if (convert) R.string.webvpn_convert_placeholder else R.string.webvpn_restore_placeholder),
                        Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (state.isError) {
                    SelectionContainer { Text(state.output, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error) }
                } else {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, bottom = 8.dp)) {
                        Text(state.output, Modifier.weight(1f).clickable {
                            try { context.startActivity(Intent(Intent.ACTION_VIEW, state.output.toUri())) }
                            catch (_: ActivityNotFoundException) { message = R.string.webvpn_open_error }
                        }.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.primary)
                        IconButton(onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText(clipboardLabel, state.output))
                            message = R.string.webvpn_copied
                        }) { Icon(Icons.Outlined.ContentCopy, stringResource(R.string.webvpn_copy)) }
                    }
                }
            }
            HorizontalDivider()
            WebVpnExplanation()
        }
    }
}

@Composable
private fun WebVpnExplanation() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.webvpn_explanation), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.webvpn_explanation_title), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(R.string.webvpn_convert_label), style = MaterialTheme.typography.labelLarge)
        Text(stringResource(R.string.webvpn_convert_description), Modifier.padding(start = 12.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.webvpn_convert_usage), Modifier.padding(start = 12.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.webvpn_restore_label), style = MaterialTheme.typography.labelLarge)
        Text(stringResource(R.string.webvpn_restore_description), Modifier.padding(start = 12.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.webvpn_restore_usage), Modifier.padding(start = 12.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
