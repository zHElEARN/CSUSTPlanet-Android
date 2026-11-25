package com.zhelearn.csustplanet.ui.components.webview

import android.content.ActivityNotFoundException
import android.net.Uri
import android.view.ViewGroup.LayoutParams
import android.webkit.WebView as AndroidWebView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.EmptyState
import com.zhelearn.csustplanet.ui.components.SnackbarMessage
import java.io.IOException

@Composable
internal fun WebView(
    url: Uri,
    controller: WebViewController,
    modifier: Modifier = Modifier,
    loadCookies: suspend () -> List<WebViewCookie> = { emptyList() },
    userScripts: List<WebViewUserScript> = emptyList(),
    messageBridge: WebViewMessageBridge? = null,
    viewportScaling: Boolean = false,
) {
    val uri = remember(url) { url.normalizeScheme() }
    if (!uri.isHttpUrl()) {
        EmptyState(R.string.web_view_invalid_url, modifier)
        return
    }
    key(uri, controller, userScripts) {
        WebViewContent(uri, controller, modifier, loadCookies, userScripts, messageBridge, viewportScaling)
    }
}

@Composable
private fun WebViewContent(
    uri: Uri,
    controller: WebViewController,
    modifier: Modifier,
    loadCookies: suspend () -> List<WebViewCookie>,
    userScripts: List<WebViewUserScript>,
    messageBridge: WebViewMessageBridge?,
    viewportScaling: Boolean,
) {
    val snackbarHost = remember { SnackbarHostState() }
    val currentLoadCookies by rememberUpdatedState(loadCookies)
    var session by remember { mutableStateOf<WebViewSession?>(null) }
    var coordinator by remember { mutableStateOf<WebViewCoordinator?>(null) }
    var messageRes by remember { mutableStateOf<Int?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        coordinator?.completeFileSelection(it)
    }

    LaunchedEffect(session, controller.initialLoadRetry) {
        val activeSession = session ?: return@LaunchedEffect
        try {
            activeSession.load(uri.toString(), currentLoadCookies())
        } catch (_: IOException) {
            controller.failLoad()
        }
    }

    SnackbarMessage(snackbarHost, messageRes) { messageRes = null }
    Box(modifier) {
        Column(Modifier.fillMaxSize()) {
            when {
                controller.isLoading && controller.progress > 0 -> LinearProgressIndicator(
                    progress = { controller.progress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
                controller.isLoading -> LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            if (controller.loadFailed) {
                EmptyState(R.string.web_view_load_error, Modifier.fillMaxWidth())
            }
            if (controller.rendererExited) return@Column
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    val browser = WebViewSession(AndroidWebView(context))
                    // Chromium uses the native layout height when sizing percentage-based HTML.
                    browser.view.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
                    val callbacks = WebViewCoordinator(
                        controller = controller,
                        scripts = userScripts,
                        messageBridge = messageBridge,
                        viewportScaling = viewportScaling,
                        openFilePicker = { params ->
                            try {
                                filePicker.launch(params.createIntent())
                                true
                            } catch (_: ActivityNotFoundException) {
                                messageRes = R.string.web_view_file_picker_error
                                false
                            }
                        },
                    )
                    callbacks.attach(browser)
                    coordinator = callbacks
                    session = browser
                    browser.view
                },
                onRelease = {
                    session?.let { coordinator?.release(it) }
                    session = null
                    coordinator = null
                },
            )
        }
        SnackbarHost(snackbarHost, Modifier.align(Alignment.BottomCenter))
    }
}
