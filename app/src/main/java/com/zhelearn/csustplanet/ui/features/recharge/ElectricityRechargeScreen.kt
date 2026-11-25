package com.zhelearn.csustplanet.ui.features.recharge

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.zhelearn.csustkit.ConnectionMode
import com.zhelearn.csustkit.SessionCookie
import com.zhelearn.csustkit.SessionInitException
import com.zhelearn.csustkit.webvpnEncryptUrl
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.webview.WebView
import com.zhelearn.csustplanet.ui.components.webview.WebViewController
import com.zhelearn.csustplanet.ui.components.webview.WebViewControlsToolbar
import com.zhelearn.csustplanet.ui.components.webview.WebViewCookie
import java.io.IOException

private const val SIGNED_IN_URL = "https://hxyxh5.csust.edu.cn/berserker-auth/cas/login/wisedu?targetUrl=https://hxyxh5.csust.edu.cn/plat/?name=loginTransit"
private const val SIGNED_OUT_URL = "https://hxyxh5.csust.edu.cn/plat/shouyeUser"

@Composable
internal fun ElectricityRechargeScreen(
    isSignedIn: Boolean,
    connectionMode: ConnectionMode,
    exportCookies: suspend () -> List<SessionCookie>,
    onBack: () -> Unit,
) {
    val controller = remember { WebViewController() }
    val uri = remember(isSignedIn, connectionMode) {
        val base = if (isSignedIn) SIGNED_IN_URL else SIGNED_OUT_URL
        (if (connectionMode == ConnectionMode.WEB_VPN) webvpnEncryptUrl(base) else base).toUri()
    }
    Scaffold(topBar = {
        PageTopAppBar(stringResource(R.string.feature_electricity_recharge), onBack) {
            WebViewControlsToolbar(controller)
        }
    }) { padding ->
        WebView(
            url = uri,
            controller = controller,
            loadCookies = {
                val cookies = try {
                    exportCookies()
                } catch (error: SessionInitException) {
                    throw IOException("Could not read the current session", error)
                }
                cookies.map { WebViewCookie(it.origin, it.setCookie) }
            },
            modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
        )
    }
}
