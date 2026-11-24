package com.zhelearn.csustplanet.data.auth

import com.zhelearn.csustkit.CsustSessionInterface
import com.zhelearn.csustkit.EduException
import com.zhelearn.csustkit.SessionCookie
import com.zhelearn.csustkit.SessionCookieException
import com.zhelearn.csustkit.SsoException
import com.zhelearn.csustkit.SsoHelperInterface
import com.zhelearn.csustkit.SsoLoginForm
import com.zhelearn.csustkit.SsoProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal class CaptchaChallenge(
    val credentials: AccountCredentials,
    val image: ByteArray,
)

internal class EducationSignInRequired(val challenge: CaptchaChallenge? = null) : Exception()

internal data class SignedInAccount(
    val username: String,
    val name: String,
    val department: String,
    val avatarUrl: String,
)

internal sealed interface LoginResult {
    data object NoSavedSession : LoginResult
    data class SignedIn(val account: SignedInAccount) : LoginResult
    class RequiresCaptcha(val challenge: CaptchaChallenge) : LoginResult
}

internal class AuthRepository(
    private val store: SessionStore,
    session: Lazy<CsustSessionInterface>,
    sso: Lazy<SsoHelperInterface>,
) {
    private val session by session
    private val sso by sso
    private val sessionMutex = Mutex()

    suspend fun restore(): LoginResult = withSession {
        val saved = store.read() ?: return@withSession LoginResult.NoSavedSession
        session.clearCookies()
        if (saved.cookies.isNotEmpty() && restoreCookies(saved.cookies)) {
            val profile = try {
                sso.getProfile()
            } catch (_: SsoException.NotLoggedIn) {
                null
            }
            if (profile != null) {
                val cookies = exportCookies()
                if (cookies.toSet() != saved.cookies.toSet()) {
                    store.write(SavedSession(saved.credentials, cookies))
                }
                return@withSession profile.toLoginResult()
            }
        }
        startSignIn(saved.credentials)
    }

    suspend fun signIn(credentials: AccountCredentials): LoginResult = withSession {
        startSignIn(credentials)
    }

    suspend fun submitCaptcha(challenge: CaptchaChallenge, answer: String): LoginResult.SignedIn =
        withSession {
            completeSignIn(challenge.credentials, sso.getLoginForm(), answer)
        }

    suspend fun refreshCaptcha(challenge: CaptchaChallenge): CaptchaChallenge =
        withSession {
            CaptchaChallenge(challenge.credentials, sso.getCaptcha())
        }

    suspend fun signOut() = withSession {
        store.clear()
        try {
            withTimeoutOrNull(5_000) { sso.logout() }
        } catch (_: SsoException) {
            // Local sign-out also works when the university service is unavailable.
        } finally {
            session.clearCookies()
        }
    }

    suspend fun <T> withEducationSession(query: suspend () -> T): T = withSession {
        repeat(2) {
            try {
                return@withSession query()
            } catch (_: EduException.NotLoggedIn) {
                loginToEducation()
            }
        }
        query()
    }

    private suspend fun loginToEducation() {
        val saved = store.read() ?: throw EducationSignInRequired()
        try {
            sso.loginToEducation()
        } catch (_: SsoException.NotLoggedIn) {
            val result = try {
                startSignIn(saved.credentials)
            } catch (_: SsoException.LoginFailed) {
                throw EducationSignInRequired()
            }
            if (result is LoginResult.RequiresCaptcha) throw EducationSignInRequired(result.challenge)
            sso.loginToEducation()
        }
        val cookies = exportCookies()
        if (cookies.toSet() != saved.cookies.toSet()) {
            store.write(SavedSession(saved.credentials, cookies))
        }
    }

    private suspend fun <T> withSession(operation: suspend () -> T): T =
        sessionMutex.withLock { withContext(Dispatchers.IO) { operation() } }

    private suspend fun startSignIn(credentials: AccountCredentials): LoginResult {
        session.clearCookies()
        val form = sso.getLoginForm()
        return if (sso.checkNeedCaptcha(credentials.username)) {
            LoginResult.RequiresCaptcha(CaptchaChallenge(credentials, sso.getCaptcha()))
        } else {
            completeSignIn(credentials, form, null)
        }
    }

    private suspend fun completeSignIn(
        credentials: AccountCredentials,
        form: SsoLoginForm,
        answer: String?,
    ): LoginResult.SignedIn {
        sso.login(form, credentials.username, credentials.password, answer)
        var finished = false
        try {
            val result = sso.getProfile().toLoginResult()
            store.write(SavedSession(credentials, exportCookies()))
            finished = true
            return result
        } finally {
            if (!finished) session.clearCookies()
        }
    }

    private fun restoreCookies(cookies: List<SavedCookie>): Boolean = try {
        session.replaceCookies(cookies.map { SessionCookie(it.origin, it.setCookie) })
        true
    } catch (_: SessionCookieException) {
        false
    }

    private fun exportCookies(): List<SavedCookie> = session.exportCookies()
        .map { SavedCookie(it.origin, it.setCookie) }

    private fun SsoProfile.toLoginResult(): LoginResult.SignedIn =
        LoginResult.SignedIn(
            SignedInAccount(
                username = userAccount,
                name = userName,
                department = deptName,
                avatarUrl = avatarUrl(),
            ),
        )
}
