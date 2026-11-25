package com.zhelearn.csustplanet.ui.components.webview

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.result.ActivityResult
import androidx.core.net.toUri
import androidx.webkit.JavaScriptExecutionWorld
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

internal data class WebViewUserScript(val source: String, val allowedOrigins: Set<String>) {
    val mainFrameScript: String
        get() = "(function () { if (window.top !== window) return;\n$source\n})();"

    fun matches(uri: Uri): Boolean = allowedOrigins.any { rule ->
        if (rule == "*") return@any true
        val origin = rule.toUri()
        val host = uri.host.orEmpty()
        val originHost = origin.host.orEmpty()
        val hostMatches = if (originHost.startsWith("*.")) {
            host.endsWith(originHost.removePrefix("*"), ignoreCase = true)
        } else {
            host.equals(originHost, ignoreCase = true)
        }
        origin.scheme == uri.scheme && hostMatches && origin.effectivePort() == uri.effectivePort()
    }

    private fun Uri.effectivePort(): Int = if (port != -1) port else if (scheme == "https") 443 else 80
}

internal data class WebViewMessageBridge(
    val name: String,
    val allowedOrigins: Set<String>,
    val onMessage: (String) -> Unit,
    val onNavigation: () -> Unit,
)

internal class WebViewCoordinator(
    private val controller: WebViewController,
    private val scripts: List<WebViewUserScript>,
    private val openFilePicker: (WebChromeClient.FileChooserParams) -> Boolean,
    private val messageBridge: WebViewMessageBridge? = null,
    private val viewportScaling: Boolean = false,
) {
    private var fileSelection: ValueCallback<Array<Uri>>? = null

    @SuppressLint("SetJavaScriptEnabled")
    fun attach(session: WebViewSession) {
        val view = session.view
        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            cacheMode = WebSettings.LOAD_NO_CACHE
            if (viewportScaling) {
                useWideViewPort = true
                builtInZoomControls = true
                displayZoomControls = false
            }
        }
        if (messageBridge != null && WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            WebViewCompat.addWebMessageListener(view, messageBridge.name, messageBridge.allowedOrigins) { _, message, _, isMainFrame, _ ->
                if (isMainFrame) message.data?.let(messageBridge.onMessage)
            }
        }
        val useDocumentEnd = registerDocumentEndScripts(view)
        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                !request.url.isHttpUrl()

            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                controller.beginLoad()
                messageBridge?.onNavigation?.invoke()
            }

            override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                controller.syncHistory()
            }

            override fun onPageFinished(view: WebView, url: String) {
                controller.syncHistory()
                if (!useDocumentEnd && !controller.loadFailed && view.url == url) {
                    val page = url.toUri()
                    scripts.filter { it.matches(page) }.forEach { script ->
                        view.evaluateJavascript(script.mainFrameScript, null)
                    }
                }
                controller.updateProgress(100)
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) controller.failLoad()
            }

            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, error: WebResourceResponse) {
                if (request.isForMainFrame) controller.failLoad()
            }

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                session.rendererExited = true
                controller.onRendererExited(view)
                return true
            }
        }
        view.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                controller.updateProgress(newProgress)
            }

            override fun onShowFileChooser(
                webView: WebView,
                filePathCallback: ValueCallback<Array<Uri>>,
                fileChooserParams: FileChooserParams,
            ): Boolean {
                completeFileSelection(null)
                fileSelection = filePathCallback
                if (!openFilePicker(fileChooserParams)) completeFileSelection(null)
                return true
            }
        }
        controller.attach(view)
    }

    private fun registerDocumentEndScripts(view: WebView): Boolean {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.JS_INJECTION_IN_FRAME_AND_WORLD)) return false
        if (scripts.isEmpty()) return true
        val world = WebViewCompat.getExecutionWorld(view, JavaScriptExecutionWorld.PAGE_WORLD_NAME)
        scripts.forEach { script ->
            WebViewCompat.addJavaScriptOnEvent(
                view,
                script.mainFrameScript,
                WebViewCompat.INJECTION_EVENT_DOCUMENT_END,
                script.allowedOrigins,
                world,
            )
        }
        return true
    }

    fun completeFileSelection(result: ActivityResult?) {
        val files = result?.let { WebChromeClient.FileChooserParams.parseResult(it.resultCode, it.data) }
        fileSelection?.onReceiveValue(files)
        fileSelection = null
    }

    fun release(session: WebViewSession) {
        completeFileSelection(null)
        controller.detach(session.view)
        session.close()
    }
}

internal fun Uri.isHttpUrl(): Boolean = (scheme == "https" || scheme == "http") && !host.isNullOrEmpty()
