package com.zhelearn.csustplanet.ui.auth

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustkit.SessionInitException
import com.zhelearn.csustkit.SsoException
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.auth.AccountCredentials
import com.zhelearn.csustplanet.data.auth.AuthRepository
import com.zhelearn.csustplanet.data.auth.CaptchaChallenge
import com.zhelearn.csustplanet.data.auth.LoginResult
import com.zhelearn.csustplanet.data.auth.SessionStorageException
import com.zhelearn.csustplanet.data.auth.SignedInAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class AuthAction { Restore, SignIn, RefreshCaptcha, SignOut }

internal data class AuthFailure(val action: AuthAction, @get:StringRes val messageRes: Int)

internal class CaptchaPrompt(val username: String, val image: ByteArray)

internal data class ReloginCaptchaUiState(val image: ByteArray, val isRefreshing: Boolean = false)

internal data class AuthUiState(
    val account: SignedInAccount? = null,
    val action: AuthAction? = null,
    val captcha: CaptchaPrompt? = null,
    val failure: AuthFailure? = null,
)

internal class AuthViewModel(private val repository: AuthRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState = _uiState.asStateFlow()
    private var pendingChallenge: CaptchaChallenge? = null
    private val _reloginCaptcha = MutableStateFlow<ReloginCaptchaUiState?>(null)
    val reloginCaptcha = _reloginCaptcha.asStateFlow()
    private var captchaActions: Channel<ReloginCaptchaAction>? = null

    init {
        restore()
    }

    fun restore() {
        if (_uiState.value.account != null) return
        perform(AuthAction.Restore) {
            clearChallenge()
            applyResult(repository.restore())
        }
    }

    fun signIn(username: String, password: String) {
        if (_uiState.value.account != null || username.isEmpty() || password.isEmpty()) return
        perform(AuthAction.SignIn) {
            clearChallenge()
            applyResult(repository.signIn(AccountCredentials(username, password)))
        }
    }

    fun submitCaptcha(answer: String) {
        val challenge = pendingChallenge ?: return
        if (answer.isEmpty()) return
        perform(AuthAction.SignIn) {
            applyResult(repository.submitCaptcha(challenge, answer))
        }
    }

    fun refreshCaptcha() {
        val challenge = pendingChallenge ?: return
        perform(AuthAction.RefreshCaptcha) {
            showChallenge(repository.refreshCaptcha(challenge))
        }
    }

    fun resetLogin() {
        if (_uiState.value.action != null) return
        clearChallenge()
        _uiState.update { it.copy(failure = null) }
    }

    fun acceptRestoredAccount(account: SignedInAccount) {
        val state = _uiState.value
        if (state.action != null || (state.account != null && state.account.username != account.username)) return
        clearChallenge()
        _uiState.update { it.copy(account = account, failure = null) }
    }

    suspend fun requestReloginCaptcha(image: ByteArray, refresh: suspend () -> ByteArray): String? =
        withContext(Dispatchers.Main.immediate) {
            val actions = Channel<ReloginCaptchaAction>(Channel.CONFLATED)
            captchaActions = actions
            var prompt = ReloginCaptchaUiState(image)
            _reloginCaptcha.value = prompt
            try {
                var action = actions.receive()
                while (action == ReloginCaptchaAction.Refresh) {
                    _reloginCaptcha.value = prompt.copy(isRefreshing = true)
                    try {
                        prompt = ReloginCaptchaUiState(refresh())
                    } catch (_: SsoException) {
                        // Keep the current image when refreshing it fails.
                    }
                    if (_reloginCaptcha.value != null) _reloginCaptcha.value = prompt
                    action = actions.receive()
                }
                (action as? ReloginCaptchaAction.Submit)?.answer
            } finally {
                captchaActions = null
                _reloginCaptcha.value = null
                actions.close()
            }
        }

    fun submitReloginCaptcha(answer: String) {
        if (answer.isNotEmpty() && _reloginCaptcha.value?.isRefreshing == false) {
            captchaActions?.trySend(ReloginCaptchaAction.Submit(answer))
        }
    }

    fun refreshReloginCaptcha() {
        if (_reloginCaptcha.value?.isRefreshing == false) {
            captchaActions?.trySend(ReloginCaptchaAction.Refresh)
        }
    }

    fun dismissReloginCaptcha() {
        captchaActions?.trySend(ReloginCaptchaAction.Cancel)
        _reloginCaptcha.value = null
    }

    fun signOut() {
        if (_uiState.value.account == null) return
        perform(AuthAction.SignOut) {
            repository.signOut()
            _uiState.update { it.copy(account = null) }
        }
    }

    private fun perform(action: AuthAction, operation: suspend () -> Unit) {
        if (_uiState.value.action != null) return
        _uiState.update { it.copy(action = action, failure = null) }
        viewModelScope.launch {
            try {
                operation()
            } catch (error: SsoException) {
                val messageRes = when (error) {
                    is SsoException.LoginFailed -> R.string.auth_credentials_rejected
                    is SsoException.NeedImproveUserInfo -> R.string.auth_improve_user_info
                    is SsoException.CaptchaRetrievalFailed -> R.string.auth_captcha_failed
                    is SsoException.Network, is SsoException.SessionRequest -> R.string.auth_network_error
                    else -> R.string.auth_service_error
                }
                showFailure(action, messageRes)
            } catch (_: SessionInitException) {
                showFailure(action, R.string.auth_network_error)
            } catch (_: SessionStorageException) {
                showFailure(action, R.string.auth_storage_error)
            } finally {
                _uiState.update { it.copy(action = null) }
            }
        }
    }

    private fun applyResult(result: LoginResult) {
        when (result) {
            LoginResult.NoSavedSession -> Unit
            is LoginResult.RequiresCaptcha -> showChallenge(result.challenge)
            is LoginResult.SignedIn -> {
                clearChallenge()
                _uiState.update { it.copy(account = result.account) }
            }
        }
    }

    private fun showChallenge(challenge: CaptchaChallenge) {
        pendingChallenge = challenge
        _uiState.update {
            it.copy(captcha = CaptchaPrompt(challenge.credentials.username, challenge.image))
        }
    }

    private fun clearChallenge() {
        pendingChallenge = null
        _uiState.update { it.copy(captcha = null) }
    }

    private fun showFailure(action: AuthAction, @StringRes messageRes: Int) {
        _uiState.update { it.copy(failure = AuthFailure(action, messageRes)) }
    }
}

private sealed interface ReloginCaptchaAction {
    data class Submit(val answer: String) : ReloginCaptchaAction
    data object Refresh : ReloginCaptchaAction
    data object Cancel : ReloginCaptchaAction
}
