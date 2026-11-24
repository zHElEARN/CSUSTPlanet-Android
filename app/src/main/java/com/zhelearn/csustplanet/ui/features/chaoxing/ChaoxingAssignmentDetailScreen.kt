package com.zhelearn.csustplanet.ui.features.chaoxing

import android.net.Uri
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.zhelearn.csustkit.SessionCookie
import com.zhelearn.csustkit.SessionInitException
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.webview.WebView
import com.zhelearn.csustplanet.ui.components.webview.WebViewController
import com.zhelearn.csustplanet.ui.components.webview.WebViewControlsToolbar
import com.zhelearn.csustplanet.ui.components.webview.WebViewCookie
import com.zhelearn.csustplanet.ui.components.webview.WebViewUserScript
import java.io.IOException

private val assignmentScripts = listOf(
    WebViewUserScript(
        source = """
            const field = document.getElementById('vx');
            if (field) field.value = '1';
            window.vx = '1';
        """.trimIndent(),
        allowedOrigins = setOf(
            "https://chaoxing.com",
            "https://*.chaoxing.com",
            "http://chaoxing.com",
            "http://*.chaoxing.com",
        ),
    ),
)

@Composable
internal fun ChaoxingAssignmentDetailScreen(
    url: String,
    exportCookies: suspend () -> List<SessionCookie>,
    onBack: () -> Unit,
) {
    val controller = remember { WebViewController() }
    val uri = remember(url) { url.toUri() }

    Scaffold(
        topBar = {
            PageTopAppBar(title = stringResource(R.string.chaoxing_detail_title), onBack = onBack) {
                WebViewControlsToolbar(controller)
            }
        },
    ) { padding ->
        WebView(
            url = uri,
            controller = controller,
            loadCookies = {
                val cookies = try {
                    exportCookies()
                } catch (error: SessionInitException) {
                    throw IOException("Could not read the current session", error)
                }
                cookies.filter { it.origin.toUri().isChaoxingHost() }
                    .map { WebViewCookie(it.origin, it.setCookie) }
            },
            userScripts = assignmentScripts,
            modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
        )
    }
}

private fun Uri.isChaoxingHost(): Boolean {
    val host = host.orEmpty().lowercase()
    return host == "chaoxing.com" || host.endsWith(".chaoxing.com")
}
