package com.zhelearn.csustplanet.ui.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustkit.SessionCookie
import androidx.annotation.StringRes
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.auth.AccountCredentials
import com.zhelearn.csustplanet.data.auth.AuthRepository
import com.zhelearn.csustplanet.data.auth.SessionStorageException
import com.zhelearn.csustplanet.ui.components.ErrorMessage
import com.zhelearn.csustplanet.ui.components.toErrorMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal class LoginViewModel(private val auth: AuthRepository) : ViewModel() {
    var username by mutableStateOf(""); private set
    var password by mutableStateOf(""); private set
    var captcha by mutableStateOf(""); private set
    var captchaImage by mutableStateOf<ByteArray?>(null); private set
    var needsCaptcha by mutableStateOf(false); private set
    var loading by mutableStateOf(true); private set
    var submitting by mutableStateOf(false); private set
    var refreshing by mutableStateOf(false); private set
    var error by mutableStateOf<ErrorMessage?>(null); private set
    private var check: Job? = null

    init { viewModelScope.launch {
        try { auth.savedCredentials()?.let { username = it.username; password = it.password } }
        catch (e: Exception) { report(e) } finally { loading = false }
    } }
    fun changeUsername(value: String) {
        check?.cancel(); username = value; needsCaptcha = false; captcha = ""; captchaImage = null
    }
    fun changePassword(value: String) { password = value }
    fun changeCaptcha(value: String) { captcha = value }
    fun clearError() { error = null }
    fun checkCaptcha() {
        if (username.isEmpty() || submitting) return
        check?.cancel()
        val account = username
        check = viewModelScope.launch { checkCaptchaFor(account) }
    }
    private suspend fun checkCaptchaFor(account: String) {
        val required = try { auth.checkNeedCaptcha(account) } catch (e: Exception) { report(e, R.string.auth_check_captcha_error); false }
        if (account != username) return
        needsCaptcha = required
        if (required) refreshCaptchaFor(account)
    }
    fun refreshCaptcha() {
        if (refreshing) return
        check?.cancel()
        val account = username
        check = viewModelScope.launch { refreshCaptchaFor(account) }
    }
    private suspend fun refreshCaptchaFor(account: String) {
        refreshing = true
        try { val image = auth.getCaptcha(); if (account == username) { captchaImage = image; captcha = "" } }
        catch (e: Exception) { report(e) } finally { refreshing = false }
    }
    fun submit() {
        if (submitting || loading || refreshing || username.isEmpty() || password.isEmpty() || (needsCaptcha && captcha.isEmpty())) return
        submitting = true
        viewModelScope.launch {
            try {
                val pending = check?.takeIf { it.isActive }
                if (pending != null) pending.join() else if (!needsCaptcha) checkCaptchaFor(username)
                if (needsCaptcha && (captcha.isEmpty() || captchaImage == null)) return@launch
                auth.signIn(username, password, captcha.takeIf { needsCaptcha })
            } catch (e: Exception) { report(e) } finally { submitting = false }
        }
    }
    fun browserSuccess(cookies: List<SessionCookie>, user: String, pass: String, usernameMode: Boolean) {
        if (submitting) return
        submitting = true
        viewModelScope.launch {
            try { auth.signInWithBrowser(cookies, if (usernameMode) AccountCredentials(user, pass) else null) }
            catch (e: Exception) { report(e, R.string.auth_browser_login_error) } finally { submitting = false }
        }
    }
    private fun report(e: Exception, @StringRes contextRes: Int? = null) {
        if (e is CancellationException) throw e
        val fallback = if (e is SessionStorageException) R.string.auth_storage_error else R.string.auth_service_error
        error = e.toErrorMessage(fallback, contextRes)
    }
}
