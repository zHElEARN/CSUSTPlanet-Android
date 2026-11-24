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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal enum class AuthAction { Restore, SignIn, RefreshCaptcha, SignOut }

internal data class AuthFailure(val action: AuthAction, @get:StringRes val messageRes: Int)

internal class CaptchaPrompt(val username: String, val image: ByteArray?)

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
        if (_uiState.value.account != null || username.isBlank() || password.isEmpty()) return
        perform(AuthAction.SignIn) {
            clearChallenge()
            applyResult(repository.signIn(AccountCredentials(username.trim(), password)))
        }
    }

    fun submitCaptcha(answer: String) {
        val challenge = pendingChallenge ?: return
        if (answer.isBlank() || _uiState.value.captcha?.image == null) return
        perform(AuthAction.SignIn) {
            try {
                applyResult(repository.submitCaptcha(challenge, answer.trim()))
            } finally {
                if (pendingChallenge === challenge) {
                    _uiState.update { it.copy(captcha = CaptchaPrompt(challenge.credentials.username, null)) }
                }
            }
        }
    }

    fun refreshCaptcha() {
        val challenge = pendingChallenge ?: return
        perform(AuthAction.RefreshCaptcha) {
            _uiState.update { it.copy(captcha = CaptchaPrompt(challenge.credentials.username, null)) }
            showChallenge(repository.refreshCaptcha(challenge))
        }
    }

    fun resetLogin() {
        if (_uiState.value.action != null) return
        clearChallenge()
        _uiState.update { it.copy(failure = null) }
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
