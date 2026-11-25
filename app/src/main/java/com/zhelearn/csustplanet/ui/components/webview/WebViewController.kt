package com.zhelearn.csustplanet.ui.components.webview

import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal class WebViewController {
    private var view by mutableStateOf<WebView?>(null)

    var canGoBack by mutableStateOf(false)
        private set
    var canGoForward by mutableStateOf(false)
        private set
    var progress by mutableIntStateOf(0)
        private set
    var loadFailed by mutableStateOf(false)
        private set
    var rendererExited by mutableStateOf(false)
        private set
    val isLoading: Boolean get() = view != null && progress < 100 && !loadFailed
    val canReload: Boolean get() = rendererExited || view != null && !isLoading

    var initialLoadRetry by mutableIntStateOf(0)
        private set

    fun evaluateJavaScript(script: String): Boolean {
        val current = view ?: return false
        if (isLoading || loadFailed || rendererExited) return false
        current.evaluateJavascript(script, null)
        return true
    }

    fun goBack() {
        view?.goBack()
        syncHistory()
    }

    fun goForward() {
        view?.goForward()
        syncHistory()
    }

    fun reload() {
        if (rendererExited) {
            rendererExited = false
            beginLoad()
            return
        }
        val current = view ?: return
        beginLoad()
        if (current.url == null) initialLoadRetry++ else current.reload()
    }

    internal fun attach(view: WebView) {
        this.view = view
        beginLoad()
        syncHistory()
    }

    internal fun detach(view: WebView) {
        if (this.view !== view) return
        this.view = null
        syncHistory()
    }

    internal fun beginLoad() {
        loadFailed = false
        progress = 0
    }

    internal fun failLoad() {
        loadFailed = true
    }

    internal fun onRendererExited(view: WebView) {
        if (this.view !== view) return
        detach(view)
        rendererExited = true
        failLoad()
    }

    internal fun updateProgress(progress: Int) {
        this.progress = progress
    }

    internal fun syncHistory() {
        canGoBack = view?.canGoBack() == true
        canGoForward = view?.canGoForward() == true
    }
}
