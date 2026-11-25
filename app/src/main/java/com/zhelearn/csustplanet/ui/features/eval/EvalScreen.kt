package com.zhelearn.csustplanet.ui.features.eval

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.zhelearn.csustkit.ConnectionMode
import com.zhelearn.csustkit.ServiceDomain
import com.zhelearn.csustkit.SessionCookie
import com.zhelearn.csustkit.SessionInitException
import com.zhelearn.csustkit.makeUrl
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.SnackbarMessage
import com.zhelearn.csustplanet.ui.components.webview.*
import java.io.IOException

private const val bridgeName = "csustEvalBridge"
private const val viewportScript = """
    var meta = document.createElement('meta');
    meta.name = 'viewport';
    meta.content = 'width=1280, initial-scale=0.3, maximum-scale=5.0, minimum-scale=0.1';
    document.head.appendChild(meta);
"""

@Composable
internal fun EvalScreen(state: EvalState, model: EvalViewModel, mode: ConnectionMode,
    exportCookies: suspend () -> List<SessionCookie>, onBack: () -> Unit) {
    val controller = remember { WebViewController() }
    val context = LocalContext.current
    val url = remember(mode) { makeUrl(mode, ServiceDomain.EVAL, "/api/manage/cas/toUrl?type=pc").toUri() }
    val origins = remember(url) { setOf("${url.scheme}://${url.authority}") }
    val scripts = remember(origins) {
        val source = context.assets.open("EvalAutofill.js").bufferedReader().use { it.readText() }
        listOf(WebViewUserScript(viewportScript, origins), WebViewUserScript(source, origins))
    }
    val bridge = remember(model, origins) { WebViewMessageBridge(bridgeName, origins, model::onMessage, model::navigationStarted) }
    val host = remember { SnackbarHostState() }
    SnackbarMessage(host, state.success, model::clearSuccess)
    Scaffold(topBar = {
        PageTopAppBar(stringResource(R.string.feature_evaluation), onBack) { WebViewControlsToolbar(controller) }
    }, snackbarHost = { SnackbarHost(host) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            WebView(url, controller, Modifier.fillMaxSize(), loadCookies = {
                try { exportCookies().map { WebViewCookie(it.origin, it.setCookie) } }
                catch (e: SessionInitException) { throw IOException("Could not read the current session", e) }
            }, userScripts = scripts, messageBridge = bridge, viewportScaling = true)
            AnimatedVisibility(visible = state.available, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
                ExtendedFloatingActionButton(onClick = model::openSheet, icon = { Icon(Icons.Outlined.AutoFixHigh, null) },
                    text = { Text(stringResource(R.string.eval_assist_fill)) })
            }
        }
    }
    if (state.sheet) {
        EvalScoreSheet(state, model::setScore, model::closeSheet) {
            val cents = model.startFill() ?: return@EvalScoreSheet
            val script = """
                (async function() {
                    try {
                        const result = await window.__CSUST_EVAL_AUTOFILL__?.fill($cents);
                        window.csustEvalBridge.postMessage(JSON.stringify({type: 'result', result: result ?? null}));
                    } catch (error) {
                        window.csustEvalBridge.postMessage(JSON.stringify({type: 'result', result: {success: false, message: '调用页面填写功能失败：' + String(error)}}));
                    }
                })();
            """.trimIndent()
            if (!controller.evaluateJavaScript(script)) model.unavailable()
        }
    }
    state.error?.let { message ->
        AlertDialog(onDismissRequest = model::clearError, title = { Text(stringResource(R.string.eval_fill_failed)) },
            text = { Text(message) }, confirmButton = { TextButton(onClick = model::clearError) { Text(stringResource(R.string.eval_ok)) } })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EvalScoreSheet(state: EvalState, onScore: (String) -> Unit, onDismiss: () -> Unit, onFill: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetGesturesEnabled = !state.filling) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.eval_score_title), style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(value = state.score, onValueChange = onScore, modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(stringResource(R.string.eval_target_score)) }, placeholder = { Text(stringResource(R.string.eval_score_example)) },
                enabled = !state.filling, isError = state.targetCents == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Text(stringResource(if (state.targetCents == null) R.string.eval_score_invalid else R.string.eval_score_range),
                color = if (state.targetCents == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.eval_score_explanation), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss, enabled = !state.filling) { Text(stringResource(R.string.eval_cancel)) }
                Button(onClick = onFill, enabled = state.targetCents != null && !state.filling) {
                    if (state.filling) CircularProgressIndicator(Modifier.padding(end = 8.dp).size(20.dp), strokeWidth = 2.dp)
                    Text(stringResource(R.string.eval_fill))
                }
            }
        }
    }
}
