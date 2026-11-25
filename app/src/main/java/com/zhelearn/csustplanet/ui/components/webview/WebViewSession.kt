package com.zhelearn.csustplanet.ui.components.webview

import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.webkit.CookieManagerCompat
import androidx.webkit.ProfileStore
import androidx.webkit.WebStorageCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.util.UUID
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex

internal data class WebViewCookie(val origin: String, val header: String)

internal class WebViewSession(val view: WebView, private val persistentSso: Boolean = false) {
    private val profile = createProfile(view, persistentSso)
    private var closed = false
    var rendererExited = false
    private val cookies: CookieManager = profile?.cookies ?: CookieManager.getInstance()

    fun getCookies(url: String): String? = cookies.getCookie(url)

    fun getCookieInfo(url: String): List<String>? =
        if (WebViewFeature.isFeatureSupported(WebViewFeature.GET_COOKIE_INFO)) {
            CookieManagerCompat.getCookieInfo(cookies, url)
        } else null

    suspend fun load(url: String, entries: List<WebViewCookie>) {
        if (closed) return
        if (profile == null) {
            // Older providers share one cookie store across WebViews.
            if (!legacySession.holdsLock(this)) {
                legacySession.lock(this)
                if (closed) {
                    legacySession.unlock(this)
                    return
                }
            }
            WebStorage.getInstance().deleteAllData()
            suspendCancellableCoroutine { continuation ->
                cookies.removeAllCookies { continuation.resume(Unit) }
            }
        }
        for (entry in entries) {
            if (closed) return
            suspendCancellableCoroutine { continuation ->
                cookies.setCookie(entry.origin, entry.header) { continuation.resume(Unit) }
            }
        }
        if (!closed) view.loadUrl(url)
    }

    fun close() {
        if (closed) return
        closed = true
        if (!rendererExited) view.stopLoading()
        if (persistentSso && profile != null) cookies.flush()
        view.destroy()
        if (profile != null && !persistentSso) {
            if (!deleteProfile(profile.store, profile.name)) {
                if (WebViewFeature.isFeatureSupported(WebViewFeature.DELETE_BROWSING_DATA)) {
                    WebStorageCompat.deleteBrowsingData(profile.storage) {}
                } else {
                    cookies.removeAllCookies(null)
                    profile.storage.deleteAllData()
                }
            }
        } else if (legacySession.holdsLock(this)) {
            cookies.removeAllCookies(null)
            WebStorage.getInstance().deleteAllData()
            legacySession.unlock(this)
        }
    }

    private data class IsolatedProfile(
        val store: ProfileStore,
        val name: String,
        val cookies: CookieManager,
        val storage: WebStorage,
    )

    companion object {
        private const val SSO_PROFILE_NAME = "csustplanet-sso"
        private const val PROFILE_PREFIX = "csustplanet-web-"
        private val legacySession = Mutex()
        private var removedAbandonedProfiles = false

        private fun createProfile(view: WebView, persistentSso: Boolean): IsolatedProfile? {
            if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return null
            val store = ProfileStore.getInstance()
            if (!removedAbandonedProfiles) {
                removedAbandonedProfiles = true
                store.allProfileNames.filter { it.startsWith(PROFILE_PREFIX) }
                    .forEach { deleteProfile(store, it) }
            }
            val name = if (persistentSso) SSO_PROFILE_NAME else PROFILE_PREFIX + UUID.randomUUID()
            WebViewCompat.setProfile(view, name)
            val profile = WebViewCompat.getProfile(view)
            return IsolatedProfile(store, name, profile.cookieManager, profile.webStorage)
        }

        private fun deleteProfile(store: ProfileStore, name: String): Boolean {
            if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return false
            return try {
                store.deleteProfile(name)
            } catch (_: IllegalStateException) {
                // Some providers retain a loaded profile until the process exits.
                false
            }
        }
    }
}
