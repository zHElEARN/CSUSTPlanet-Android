package com.zhelearn.csustplanet.ui.auth

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup.LayoutParams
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
import com.zhelearn.csustkit.SessionCookie
import com.zhelearn.csustplanet.ui.components.webview.WebViewSession
import org.json.JSONObject

private const val AUTH_ORIGIN = "https://authserver.csust.edu.cn"
private const val EHALL_ORIGIN = "https://ehall.csust.edu.cn"
private const val LOGIN_URL = "$AUTH_ORIGIN/authserver/login?service=https%3A%2F%2Fehall.csust.edu.cn%2Flogin"

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun SsoBrowser(initialUsername: String, initialPassword: String, onSuccess: (List<SessionCookie>, String, String, Boolean) -> Unit) {
    val callback by rememberUpdatedState(onSuccess)
    var session by remember { mutableStateOf<WebViewSession?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(session) { session?.load(LOGIN_URL, emptyList()) }
    Box(Modifier.fillMaxSize().clipToBounds()) {
    AndroidView(
        modifier = Modifier.fillMaxSize().clipToBounds(),
        factory = { context ->
            val browser = WebViewSession(AndroidWebView(context))
            val view = browser.view
            // Chromium uses the native layout height for percentage-based page layouts.
            view.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
            var username = initialUsername
            var password = initialPassword
            var usernameMode = true
            var completed = false
            val messaging = WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)
            view.settings.apply { javaScriptEnabled = true; domStorageEnabled = true; allowFileAccess = false }
            if (messaging) {
                WebViewCompat.addWebMessageListener(view, "ssoFields", setOf(AUTH_ORIGIN)) { _, message, _, isMainFrame, _ ->
                    if (isMainFrame) {
                        val data = try { JSONObject(message.data ?: "") } catch (_: Exception) { null }
                        data?.optString("username")?.let { username = it }
                        data?.optString("password")?.let { password = it }
                    }
                }
            }
            view.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: AndroidWebView, request: WebResourceRequest): Boolean =
                    request.url.scheme !in listOf("https", "http")
                override fun onPageStarted(view: AndroidWebView, url: String, favicon: Bitmap?) {
                    loading = true
                    failed = false
                    if (url.contains("login?type=userNameLogin")) usernameMode = true
                    if (url.contains("login?type=dynamicLogin")) usernameMode = false
                    val uri = Uri.parse(url)
                    if (uri.host != "ehall.csust.edu.cn" || uri.path !in listOf("/index.html", "/default/index.html")) completed = false
                }
                override fun onReceivedError(view: AndroidWebView, request: WebResourceRequest, error: WebResourceError) {
                    if (request.isForMainFrame) { failed = true; loading = false }
                }
                override fun onPageFinished(view: AndroidWebView, url: String) {
                    loading = false
                    val uri = Uri.parse(url)
                    if (uri.scheme == "https" && uri.host == "authserver.csust.edu.cn") {
                        val u = JSONObject.quote(username)
                        val p = JSONObject.quote(password)
                        val script = """(function(){
                            const u=document.getElementById('username'), p=document.getElementById('password');
                            if(u && !u.value) u.value=$u; if(p && !p.value) p.value=$p;
                            function send(){if(window.ssoFields) window.ssoFields.postMessage(JSON.stringify({username:u?u.value:'',password:p?p.value:''}));}
                            if(u) u.addEventListener('input',send); if(p) p.addEventListener('input',send);
                            document.addEventListener('submit',send,true);
                        })();"""
                        view.evaluateJavascript(script, null)
                    }
                    if (!completed && uri.scheme == "https" && uri.host == "ehall.csust.edu.cn" && uri.path in listOf("/index.html", "/default/index.html")) {
                        completed = true
                        val cookies = listOf(
                            "$AUTH_ORIGIN/authserver/login" to "/authserver",
                            "$AUTH_ORIGIN/" to "/",
                            "$EHALL_ORIGIN/" to "/",
                        ).flatMap { (origin, path) ->
                            browser.getCookies(origin).orEmpty().split(';').mapNotNull { item ->
                                item.trim().takeIf { it.contains('=') }?.let { SessionCookie(origin, "$it; Path=$path; Secure") }
                            }
                        }
                        callback(cookies, username, password, usernameMode && messaging && username.isNotEmpty() && password.isNotEmpty())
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
            if (failed) TextButton(onClick = { failed = false; session?.view?.reload() }) {
                Text(stringResource(R.string.auth_web_retry))
            }
        }
    }
}
