package com.zhelearn.csustplanet.ui.auth

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup.LayoutParams
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView as AndroidWebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import com.zhelearn.csustplanet.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.zhelearn.csustkit.ConnectionMode
import com.zhelearn.csustkit.ServiceDomain
import com.zhelearn.csustkit.makeUrl
import com.zhelearn.csustkit.SessionCookie
import com.zhelearn.csustplanet.ui.components.webview.WebViewSession
import org.json.JSONObject

private const val AUTH_ORIGIN = "https://authserver.csust.edu.cn"
private const val EHALL_ORIGIN = "https://ehall.csust.edu.cn"
private const val LOGIN_PATH = "/authserver/login?service=https%3A%2F%2Fehall.csust.edu.cn%2Flogin"
private const val VPN_ORIGIN = "https://vpn.csust.edu.cn"

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun SsoBrowser(initialUsername: String, initialPassword: String, mode: ConnectionMode, onSuccess: (List<SessionCookie>, String, String, Boolean) -> Unit) {
    val callback by rememberUpdatedState(onSuccess)
    val loginUrl = remember(mode) { makeUrl(mode, ServiceDomain.AUTH_SERVER, LOGIN_PATH) }
    val authBase = remember(mode) { makeUrl(mode, ServiceDomain.AUTH_SERVER, "/authserver/") }
    val successUrls = remember(mode) { listOf("/index.html", "/default/index.html").map { makeUrl(mode, ServiceDomain.EHALL, it) } }
    val authOrigin = if (mode == ConnectionMode.WEB_VPN) VPN_ORIGIN else AUTH_ORIGIN
    fun isAuthPage(url: String?): Boolean = url != null && url.startsWith(authBase)
    fun isSuccessPage(url: String): Boolean {
        val uri = Uri.parse(url)
        return successUrls.any { expected ->
            val target = Uri.parse(expected)
            uri.scheme == target.scheme && uri.host == target.host && uri.port == target.port && uri.path == target.path
        }
    }
    var session by remember { mutableStateOf<WebViewSession?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var rendererExited by remember { mutableStateOf(false) }
    LaunchedEffect(session) { session?.load(loginUrl, emptyList()) }
    Box(Modifier.fillMaxSize().clipToBounds()) {
    if (!rendererExited) AndroidView(
        modifier = Modifier.fillMaxSize().clipToBounds(),
        factory = { context ->
            val browser = WebViewSession(AndroidWebView(context), persistentSso = true)
            val view = browser.view
            // Chromium uses the native layout height for percentage-based page layouts.
            view.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
            var username = initialUsername
            var password = initialPassword
            var usernameMode = true
            var completed = false
            val visitedUrls = linkedSetOf(loginUrl, authBase, makeUrl(mode, ServiceDomain.EHALL, "/"))
            if (mode == ConnectionMode.WEB_VPN) {
                visitedUrls.add("$VPN_ORIGIN/")
                visitedUrls.add("$VPN_ORIGIN/enclient/")
            } else {
                visitedUrls.add("$AUTH_ORIGIN/")
            }
            fun rememberUrl(url: String) {
                val uri = Uri.parse(url)
                if (uri.scheme == "https" && uri.host in setOf("authserver.csust.edu.cn", "ehall.csust.edu.cn", "vpn.csust.edu.cn")) {
                    visitedUrls.add(uri.buildUpon().clearQuery().fragment(null).build().toString())
                }
            }
            val messaging = WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)
            view.settings.apply { javaScriptEnabled = true; domStorageEnabled = true; allowFileAccess = false }
            if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                WebViewCompat.addWebMessageListener(view, "ssoFields", setOf(authOrigin)) { _, message, _, isMainFrame, _ ->
                    if (isMainFrame && isAuthPage(view.url)) {
                        val data = try { JSONObject(message.data ?: "") } catch (_: Exception) { null }
                        data?.optString("username")?.let { username = it }
                        data?.optString("password")?.let { password = it }
                    }
                }
            }
            view.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: AndroidWebView, request: WebResourceRequest): Boolean {
                    if (request.isForMainFrame) rememberUrl(request.url.toString())
                    return request.url.scheme !in listOf("https", "http")
                }
                override fun onPageStarted(view: AndroidWebView, url: String, favicon: Bitmap?) {
                    loading = true
                    failed = false
                    if (url.contains("login?type=userNameLogin")) usernameMode = true
                    if (url.contains("login?type=dynamicLogin")) usernameMode = false
                    completed = false
                    rememberUrl(url)
                }
                override fun onReceivedError(view: AndroidWebView, request: WebResourceRequest, error: WebResourceError) {
                    if (request.isForMainFrame) { failed = true; loading = false }
                }
                override fun onRenderProcessGone(view: AndroidWebView, detail: RenderProcessGoneDetail): Boolean {
                    browser.rendererExited = true
                    rendererExited = true
                    failed = true
                    loading = false
                    return true
                }
                override fun onPageFinished(view: AndroidWebView, url: String) {
                    loading = false
                    if (isAuthPage(url)) {
                        val u = JSONObject.quote(username)
                        val p = JSONObject.quote(password)
                        val script = """(function(){
                            const u=document.getElementById('username'), p=document.getElementById('password');
                            if(u && !u.value) u.value=$u; if(p && !p.value) p.value=$p;
                            function send(){if(window.ssoFields) window.ssoFields.postMessage(JSON.stringify({username:u?u.value:'',password:p?p.value:''}));}
                            for (const input of [u, p]) {
                                if (!input) continue;
                                input.addEventListener('input', send);
                                new MutationObserver(send).observe(input, {attributes:true, attributeFilter:['value']});
                            }
                            document.addEventListener('submit',send,true);
                        })();"""
                        view.evaluateJavascript(script, null)
                    }
                    if (!completed && !failed && view.url == url && isSuccessPage(url)) {
                        completed = true
                        val cookieRecords = mutableListOf<SessionCookie>()
                        val seen = mutableSetOf<Pair<String, String>>()
                        for (origin in visitedUrls) {
                            val uri = Uri.parse(origin)
                            val info = browser.getCookieInfo(origin)
                            val headers = info ?: browser.getCookies(origin).orEmpty().split(';').mapNotNull { item ->
                                item.trim().takeIf { it.contains('=') }?.let {
                                    val path = uri.path?.substringBeforeLast('/', "")?.ifEmpty { "/" } ?: "/"
                                    "$it; Path=$path; Secure"
                                }
                            }
                            for (header in headers) {
                                // The same cookie can match several visited URLs.
                                if (seen.add(uri.host.orEmpty() to header)) cookieRecords.add(SessionCookie(origin, header))
                            }
                        }
                        callback(
                            cookieRecords,
                            username,
                            password,
                            usernameMode && messaging && username.isNotEmpty() && password.isNotEmpty(),
                        )
                    }
                }
            }
            session = browser
            view
        },
        onRelease = { session?.close(); session = null },
    )
        Column {
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (rendererExited) TextButton(onClick = {
                failed = false
                rendererExited = false
                loading = true
            }) {
                Text(stringResource(R.string.auth_web_retry))
            } else if (failed) TextButton(onClick = { failed = false; session?.view?.reload() }) {
                Text(stringResource(R.string.auth_web_retry))
            }
        }
    }
}
