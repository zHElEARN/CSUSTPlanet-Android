package com.zhelearn.csustplanet.data.auth

import android.util.Log
import com.zhelearn.csustkit.CampusCardException
import com.zhelearn.csustkit.CampusCardHelperInterface
import com.zhelearn.csustkit.ChaoxingException
import com.zhelearn.csustkit.ChaoxingHelperInterface
import com.zhelearn.csustkit.CsustSessionInterface
import com.zhelearn.csustkit.EduException
import com.zhelearn.csustkit.EduHelperInterface
import com.zhelearn.csustkit.MoocException
import com.zhelearn.csustkit.MoocHelperInterface
import com.zhelearn.csustkit.SessionCookie
import com.zhelearn.csustkit.SessionCookieException
import com.zhelearn.csustkit.SessionInitException
import com.zhelearn.csustkit.SsoException
import com.zhelearn.csustkit.SsoHelperInterface
import com.zhelearn.csustkit.SsoProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

internal data class SignedInAccount(
    val username: String,
    val name: String,
    val department: String,
    val avatarUrl: String,
)

internal data class AuthState(
    val account: SignedInAccount? = null,
    val isSigningIn: Boolean = false,
    val isSigningOut: Boolean = false,
    val signOutFailed: Boolean = false,
)

internal data class ReloginCaptcha(val image: ByteArray, val isRefreshing: Boolean = false)

internal class AuthRepository(
    private val store: SessionStore,
    networkSession: Lazy<CsustSessionInterface>,
    sso: Lazy<SsoHelperInterface>,
    edu: Lazy<EduHelperInterface>,
    mooc: Lazy<MoocHelperInterface>,
    campusCardHelper: Lazy<CampusCardHelperInterface>,
    chaoxing: Lazy<ChaoxingHelperInterface>,
) {
    private val session by networkSession
    private val sso by sso
    private val edu by edu
    private val mooc by mooc
    private val campusCard by campusCardHelper
    private val chaoxing by chaoxing
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val cookieSaveMutex = Mutex()
    private var ssoLoginTask: Deferred<Unit>? = null
    private var educationLoginTask: Deferred<Unit>? = null
    private var campusCardLoginTask: Deferred<Unit>? = null
    private var moocLoginTask: Deferred<Unit>? = null
    private var chaoxingLoginTask: Deferred<Unit>? = null
    private var subsystemLoginJob: Job? = null

    private val _state = MutableStateFlow(AuthState())
    val state = _state.asStateFlow()
    private val _reloginCaptcha = MutableStateFlow<ReloginCaptcha?>(null)
    val reloginCaptcha = _reloginCaptcha.asStateFlow()
    private var captchaActions: Channel<CaptchaAction>? = null

    private val loadCookies = scope.async(start = CoroutineStart.LAZY) {
        val saved = try {
            readSavedSession()
        } catch (_: SessionStorageException) {
            Log.w(TAG, "Could not read the saved cookies")
            return@async
        }
        campusCard.setToken(saved?.campusCardToken)
        val cookies = saved?.cookies.orEmpty()
        if (cookies.isNotEmpty()) {
            try {
                session.replaceCookies(cookies.map { SessionCookie(it.origin, it.setCookie) })
            } catch (_: SessionCookieException) {
                session.clearCookies()
            }
        }
    }

    fun restore() {
        scope.launch {
            try {
                reloginSso()
                startSubsystemLogins()
            } catch (error: SsoException) {
                Log.d(TAG, "SSO restore ended: ${error.javaClass.simpleName}")
            } catch (error: SessionInitException) {
                Log.w(TAG, "Could not initialize the SSO session")
            } catch (error: SessionStorageException) {
                Log.w(TAG, "Could not read or save the SSO session")
            }
        }
    }

    suspend fun savedCredentials(): AccountCredentials? = readSavedSession()?.credentials

    suspend fun checkNeedCaptcha(username: String): Boolean = sso.checkNeedCaptcha(username)

    suspend fun getCaptcha(): ByteArray = sso.getCaptcha()

    suspend fun signIn(username: String, password: String, captcha: String?) = withContext(Dispatchers.Main.immediate) {
        val current = _state.value
        if (current.account != null || current.isSigningIn || current.isSigningOut) return@withContext
        withSsoLogin {
            loadCookies.await()
            val profile = currentProfile() ?: run {
                val form = sso.getLoginForm()
                sso.login(form, username, password, captcha)
                campusCard.setToken(null)
                val credentials = AccountCredentials(username, password)
                withContext(Dispatchers.IO) {
                    store.write(SavedSession(credentials, emptyList()))
                }
                sso.getProfile()
            }
            updateProfile(profile)
        }
        startSubsystemLogins()
    }

    suspend fun signInWithBrowser(cookies: List<SessionCookie>, credentials: AccountCredentials?) =
        withContext(Dispatchers.Main.immediate) {
            if (_state.value.account != null || _state.value.isSigningOut) return@withContext
            withSsoLogin {
                loadCookies.await()
                val previousCookies = session.exportCookies()
                try {
                    session.updateCookies(cookies)
                    val profile = sso.getProfile()
                    val previous = readSavedSession()
                    withContext(Dispatchers.IO) {
                        store.write(SavedSession(credentials ?: previous?.credentials, emptyList()))
                    }
                    campusCard.setToken(null)
                    updateProfile(profile)
                } catch (error: Exception) {
                    session.replaceCookies(previousCookies)
                    throw error
                }
            }
            startSubsystemLogins()
        }

    fun signOut() {
        scope.launch {
            val current = _state.value
            if (current.account == null || current.isSigningOut) return@launch
            _state.update { it.copy(isSigningOut = true, signOutFailed = false) }
            try {
                val loginJobs = listOfNotNull(
                    ssoLoginTask,
                    subsystemLoginJob,
                    educationLoginTask,
                    moocLoginTask,
                    campusCardLoginTask,
                    chaoxingLoginTask,
                )
                loginJobs.forEach { it.cancel() }
                loginJobs.joinAll()

                withTimeoutOrNull(3.seconds) {
                    listOf(
                        launch { attemptAuthAction("education logout") { edu.logout() } },
                        launch { attemptAuthAction("online course logout") { mooc.logout() } },
                        launch { attemptAuthAction("campus card logout") { campusCard.logout() } },
                        launch { attemptAuthAction("SSO logout") { sso.logout() } },
                    ).joinAll()
                }
                withContext(Dispatchers.IO) { store.clear() }
            } catch (_: SessionStorageException) {
                _state.update { it.copy(signOutFailed = true) }
            } finally {
                session.clearCookies()
                campusCard.setToken(null)
                _state.update { it.copy(account = null, isSigningOut = false) }
            }
        }
    }

    suspend fun <T> withSsoSession(operation: suspend () -> T): T {
        loadCookies.await()
        repeat(2) {
            try {
                return operation()
            } catch (_: SsoException.NotLoggedIn) {
                try {
                    withContext(Dispatchers.Main.immediate) { reloginSso() }
                } catch (_: SsoException.NotLoggedIn) {
                    // Retry the request, as for the other authenticated systems.
                }
            }
        }
        return operation()
    }

    suspend fun <T> withMoocSession(operation: suspend () -> T): T = withSubsystemSession(
        operation = operation,
        isNotLoggedIn = { it is MoocException.NotLoggedIn },
        login = ::loginToMooc,
    )

    suspend fun <T> withEducationSession(operation: suspend () -> T): T = withSubsystemSession(
        operation = operation,
        isNotLoggedIn = { it is EduException.NotLoggedIn },
        login = ::loginToEducation,
    )

    suspend fun <T> withCampusCardSession(operation: suspend () -> T): T = withSubsystemSession(
        operation = operation,
        isNotLoggedIn = { it is CampusCardException.NotLoggedIn },
        login = ::loginToCampusCard,
    )

    suspend fun <T> withChaoxingSession(operation: suspend () -> T): T = withSubsystemSession(
        operation = operation,
        isNotLoggedIn = { it is ChaoxingException.NotLoggedIn },
        login = ::loginToChaoxing,
    )

    suspend fun exportCookies(): List<SessionCookie> {
        loadCookies.await()
        return session.exportCookies()
    }

    private suspend fun <T> withSubsystemSession(
        operation: suspend () -> T,
        isNotLoggedIn: (Exception) -> Boolean,
        login: suspend () -> Unit,
    ): T {
        loadCookies.await()
        repeat(2) {
            try {
                return operation()
            } catch (error: Exception) {
                if (!isNotLoggedIn(error)) throw error
                try {
                    withContext(Dispatchers.Main.immediate) {
                        reloginSso()
                        login()
                    }
                } catch (loginError: Exception) {
                    if (!isNotLoggedIn(loginError)) throw loginError
                }
            }
        }
        return operation()
    }

    private suspend fun reloginSso() = withSsoLogin {
        loadCookies.await()
        val profile = currentProfile() ?: run {
            val credentials = savedCredentials() ?: throw SsoException.NotLoggedIn("统一身份认证未登录")
            val form = sso.getLoginForm()
            val answer = if (sso.checkNeedCaptcha(credentials.username)) {
                requestReloginCaptcha() ?: throw SsoException.NotLoggedIn("统一身份认证重登已取消")
            } else {
                null
            }
            sso.login(form, credentials.username, credentials.password, answer)
            sso.getProfile()
        }
        updateProfile(profile)
    }

    private suspend fun withSsoLogin(operation: suspend () -> Unit) {
        if (_state.value.isSigningOut) throw SsoException.NotLoggedIn("统一身份认证正在退出")
        ssoLoginTask?.let { return it.await() }
        val task = scope.async(start = CoroutineStart.LAZY) {
            _state.update { it.copy(isSigningIn = true, signOutFailed = false) }
            try {
                operation()
            } finally {
                ssoLoginTask = null
                _state.update { it.copy(isSigningIn = false) }
            }
        }
        ssoLoginTask = task
        task.await()
    }

    private fun startSubsystemLogins() {
        if (_state.value.isSigningOut || subsystemLoginJob?.isActive == true) return
        subsystemLoginJob = scope.launch {
            supervisorScope {
                launch { attemptAuthAction("education login", ::loginToEducation) }
                launch { attemptAuthAction("online course login", ::loginToMooc) }
                launch { attemptAuthAction("campus card login", ::loginToCampusCard) }
                launch { attemptAuthAction("Chaoxing login", ::loginToChaoxing) }
            }
        }
    }

    private suspend fun attemptAuthAction(name: String, operation: suspend () -> Unit) {
        try {
            operation()
        } catch (error: Exception) {
            when (error) {
                is SsoException, is EduException, is MoocException, is CampusCardException,
                is ChaoxingException, is SessionStorageException -> {
                    Log.w(TAG, "Failed $name: ${error.javaClass.simpleName}")
                }
                else -> throw error
            }
        }
    }

    private suspend fun loginToEducation() {
        if (_state.value.isSigningOut) throw SsoException.NotLoggedIn("统一身份认证正在退出")
        educationLoginTask?.let { return it.await() }
        val task = scope.async(start = CoroutineStart.LAZY) {
            try {
                if (edu.isLoggedIn()) return@async
                sso.loginToEducation()
                if (!edu.isLoggedIn()) throw EduException.NotLoggedIn("教务系统未登录")
                saveCookies()
            } finally {
                educationLoginTask = null
            }
        }
        educationLoginTask = task
        task.await()
    }

    private suspend fun loginToMooc() {
        if (_state.value.isSigningOut) throw SsoException.NotLoggedIn("统一身份认证正在退出")
        moocLoginTask?.let { return it.await() }
        val task = scope.async(start = CoroutineStart.LAZY) {
            try {
                if (mooc.isLoggedIn()) return@async
                sso.loginToMooc()
                if (!mooc.isLoggedIn()) throw MoocException.NotLoggedIn("网络课程平台未登录")
                saveCookies()
            } finally {
                moocLoginTask = null
            }
        }
        moocLoginTask = task
        task.await()
    }

    private suspend fun loginToCampusCard() {
        if (_state.value.isSigningOut) throw SsoException.NotLoggedIn("统一身份认证正在退出")
        campusCardLoginTask?.let { return it.await() }
        val task = scope.async(start = CoroutineStart.LAZY) {
            try {
                if (campusCard.isLoggedIn()) return@async
                campusCard.syncToken(sso.loginToCampusCard())
                if (!campusCard.isLoggedIn()) throw CampusCardException.NotLoggedIn("校园卡系统未登录")
                saveCookies(campusCard.token())
            } finally {
                campusCardLoginTask = null
            }
        }
        campusCardLoginTask = task
        task.await()
    }

    private suspend fun loginToChaoxing() {
        if (_state.value.isSigningOut) throw SsoException.NotLoggedIn("统一身份认证正在退出")
        chaoxingLoginTask?.let { return it.await() }
        val task = scope.async(start = CoroutineStart.LAZY) {
            try {
                if (chaoxing.isLoggedIn()) return@async
                sso.loginToChaoxing()
                if (!chaoxing.isLoggedIn()) throw ChaoxingException.NotLoggedIn("学习通未登录")
                saveCookies()
            } finally {
                chaoxingLoginTask = null
            }
        }
        chaoxingLoginTask = task
        task.await()
    }

    private suspend fun requestReloginCaptcha(): String? {
        var prompt = ReloginCaptcha(getCaptcha())
        val actions = Channel<CaptchaAction>(Channel.CONFLATED)
        captchaActions = actions
        _reloginCaptcha.value = prompt
        try {
            var action = actions.receive()
            while (action == CaptchaAction.Refresh) {
                _reloginCaptcha.value = prompt.copy(isRefreshing = true)
                try {
                    prompt = ReloginCaptcha(getCaptcha())
                } catch (_: SsoException) {
                    Log.d(TAG, "Could not refresh the SSO captcha")
                }
                _reloginCaptcha.value = prompt
                action = actions.receive()
            }
            return (action as? CaptchaAction.Submit)?.answer
        } finally {
            captchaActions = null
            _reloginCaptcha.value = null
            actions.close()
        }
    }

    fun submitReloginCaptcha(answer: String) {
        if (answer.isNotEmpty() && _reloginCaptcha.value?.isRefreshing == false) {
            captchaActions?.trySend(CaptchaAction.Submit(answer))
        }
    }

    fun refreshReloginCaptcha() {
        if (_reloginCaptcha.value?.isRefreshing == false) {
            captchaActions?.trySend(CaptchaAction.Refresh)
        }
    }

    fun dismissReloginCaptcha() {
        captchaActions?.trySend(CaptchaAction.Cancel)
    }

    private suspend fun currentProfile(): SsoProfile? = try {
        sso.getProfile()
    } catch (_: SsoException) {
        null
    }

    private suspend fun updateProfile(profile: SsoProfile) {
        saveCookies()
        _state.update {
            it.copy(account = SignedInAccount(profile.userAccount, profile.userName, profile.deptName, profile.avatarUrl()))
        }
    }

    private suspend fun readSavedSession(): SavedSession? = withContext(Dispatchers.IO) { store.read() }

    private suspend fun saveCookies(verifiedCampusCardToken: String? = null) = withContext(Dispatchers.IO) {
        cookieSaveMutex.withLock {
            val saved = store.read() ?: return@withLock
            val cookies = session.exportCookies().map { SavedCookie(it.origin, it.setCookie) }
            val campusCardToken = verifiedCampusCardToken ?: saved.campusCardToken
            if (cookies.toSet() != saved.cookies.toSet() || campusCardToken != saved.campusCardToken) {
                store.write(SavedSession(saved.credentials, cookies, campusCardToken))
            }
        }
    }

    private sealed interface CaptchaAction {
        data class Submit(val answer: String) : CaptchaAction
        data object Refresh : CaptchaAction
        data object Cancel : CaptchaAction
    }

    private companion object {
        const val TAG = "AuthRepository"
    }
}
