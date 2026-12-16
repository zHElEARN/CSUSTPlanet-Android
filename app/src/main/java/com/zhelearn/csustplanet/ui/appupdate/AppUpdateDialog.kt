package com.zhelearn.csustplanet.ui.appupdate

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zhelearn.csustplanet.BuildConfig
import com.zhelearn.csustplanet.R

@Composable
internal fun AppUpdateDialogHost(viewModel: AppUpdateViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val prompt = state.prompt ?: return
    val context = LocalContext.current
    AppUpdateDialog(
        prompt = prompt,
        savingIgnore = state.savingIgnore,
        error = state.error,
        onDismiss = viewModel::dismiss,
        onIgnore = viewModel::ignore,
        onOpenDownload = { url ->
            val intent = Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
            try {
                context.startActivity(intent)
                viewModel.downloadOpened()
            } catch (_: ActivityNotFoundException) {
                viewModel.downloadOpenFailed()
            } catch (_: SecurityException) {
                viewModel.downloadOpenFailed()
            }
        },
    )
}

@Composable
private fun AppUpdateDialog(
    prompt: AppUpdatePrompt,
    savingIgnore: Boolean,
    error: Int?,
    onDismiss: () -> Unit,
    onIgnore: () -> Unit,
    onOpenDownload: (String) -> Unit,
) {
    val version = prompt.version
    val downloadPageUrl = prompt.downloadPageUrl
    val canDismiss = !prompt.forceUpdate && !savingIgnore
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnBackPress = canDismiss, dismissOnClickOutside = canDismiss),
        title = {
            Text(stringResource(if (prompt.forceUpdate) R.string.app_update_required else R.string.app_update_available))
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.app_update_version_transition, BuildConfig.VERSION_NAME, version.versionName))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.app_update_release_notes), style = MaterialTheme.typography.titleSmall)
                    Text(version.releaseNotes.ifBlank { stringResource(R.string.app_update_no_release_notes) })
                }
                val errorRes = error ?: R.string.app_update_invalid_download_url.takeIf { downloadPageUrl == null }
                if (errorRes != null) {
                    Text(
                        text = stringResource(errorRes),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { downloadPageUrl?.let(onOpenDownload) }, enabled = downloadPageUrl != null && !savingIgnore) {
                Text(stringResource(R.string.app_update_now))
            }
        },
        dismissButton = if (prompt.forceUpdate) null else {
            if (prompt.manual) {
                { TextButton(onClick = onDismiss) { Text(stringResource(R.string.app_update_close)) } }
            } else {
                { TextButton(onClick = onIgnore, enabled = !savingIgnore) { Text(stringResource(R.string.app_update_ignore)) } }
            }
        },
    )
}
