package com.zhelearn.csustplanet.ui.auth

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.zhelearn.csustkit.SessionInitException
import com.zhelearn.csustkit.SsoException
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.auth.AuthRepository
import com.zhelearn.csustplanet.data.auth.AuthState
import com.zhelearn.csustplanet.data.auth.SessionStorageException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun LoginScreen(
    state: AuthState,
    auth: AuthRepository,
    onBack: () -> Unit,
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isLoadingCredentials by remember { mutableStateOf(true) }
    var isSubmitting by remember { mutableStateOf(false) }
    var usernameFocused by remember { mutableStateOf(false) }
    var needsCaptcha by remember { mutableStateOf(false) }
    var captchaImage by remember { mutableStateOf<ByteArray?>(null) }
    var captchaAnswer by remember { mutableStateOf("") }
    var isRefreshingCaptcha by remember { mutableStateOf(false) }
    var captchaCheck by remember { mutableStateOf<Job?>(null) }
    var errorRes by remember { mutableStateOf<Int?>(null) }
    val captchaBitmap = rememberCaptchaBitmap(captchaImage)
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val canEdit = !isLoadingCredentials && !isSubmitting && !state.isSigningIn &&
        !state.isSigningOut && state.account == null
    val canSubmit = canEdit && !isRefreshingCaptcha && username.isNotEmpty() && password.isNotEmpty() &&
        (!needsCaptcha || (captchaBitmap != null && captchaAnswer.isNotEmpty()))

    suspend fun refreshCaptcha(account: String) {
        isRefreshingCaptcha = true
        try {
            val image = auth.getCaptcha()
            if (username == account) {
                captchaImage = image
                captchaAnswer = ""
            }
        } catch (error: Exception) {
            if (username == account) errorRes = error.authErrorMessage()
        } finally {
            isRefreshingCaptcha = false
        }
    }

    suspend fun checkCaptcha(account: String) {
        val required = try {
            auth.checkNeedCaptcha(account)
        } catch (error: Exception) {
            errorRes = error.authErrorMessage()
            false
        }
        if (username == account) {
            needsCaptcha = required
            if (required) refreshCaptcha(account)
        }
    }

    val submit = {
        if (canSubmit && !isSubmitting) {
            isSubmitting = true
            errorRes = null
            focusManager.clearFocus()
            scope.launch {
                try {
                    val pendingCheck = captchaCheck?.takeIf { it.isActive }
                    if (pendingCheck != null) {
                        pendingCheck.join()
                    } else if (!needsCaptcha) {
                        checkCaptcha(username)
                    }
                    if (needsCaptcha && captchaAnswer.isEmpty()) return@launch
                    auth.signIn(username, password, captchaAnswer.takeIf { needsCaptcha })
                } catch (error: Exception) {
                    errorRes = error.authErrorMessage()
                } finally {
                    isSubmitting = false
                }
            }
        }
        Unit
    }

    LaunchedEffect(auth) {
        try {
            auth.savedCredentials()?.let {
                username = it.username
                password = it.password
            }
        } catch (error: SessionStorageException) {
            errorRes = error.authErrorMessage()
        } finally {
            isLoadingCredentials = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.profile_sign_in)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.auth_navigate_back),
                        )
                    }
                },
            )
        },
    ) { contentPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .consumeWindowInsets(contentPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        captchaCheck?.cancel()
                        username = it
                        needsCaptcha = false
                        captchaImage = null
                        captchaAnswer = ""
                    },
                    modifier = Modifier.fillMaxWidth().onFocusChanged { focus ->
                        val lostFocus = usernameFocused && !focus.isFocused
                        usernameFocused = focus.isFocused
                        if (lostFocus && !isSubmitting && canEdit && username.isNotEmpty()) {
                            captchaCheck?.cancel()
                            val account = username
                            captchaCheck = scope.launch { checkCaptcha(account) }
                        }
                    },
                    label = { Text(stringResource(R.string.auth_username)) },
                    singleLine = true,
                    enabled = canEdit,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
                )

                if (needsCaptcha) {
                    CaptchaFields(
                        bitmap = captchaBitmap,
                        answer = captchaAnswer,
                        canEdit = canEdit && !isRefreshingCaptcha,
                        onAnswerChange = { captchaAnswer = it },
                        onRefresh = {
                            val account = username
                            captchaCheck = scope.launch { refreshCaptcha(account) }
                        },
                        onSubmit = submit,
                    )
                }

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.auth_password)) },
                    singleLine = true,
                    enabled = canEdit,
                    visualTransformation = if (showPassword) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = { showPassword = !showPassword },
                            enabled = canEdit,
                        ) {
                            Icon(
                                if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = stringResource(
                                    if (showPassword) R.string.auth_hide_password
                                    else R.string.auth_show_password,
                                ),
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                )
                Text(
                    text = stringResource(R.string.auth_credential_notice),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                errorRes?.let {
                    Text(
                        text = stringResource(it),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Button(onClick = submit, enabled = canSubmit, modifier = Modifier.fillMaxWidth()) {
                    if (isSubmitting || state.isSigningIn) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(end = 8.dp).size(22.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                    Text(stringResource(if (state.isSigningIn) R.string.auth_signing_in else R.string.auth_sign_in))
                }
                TextButton(onClick = {}, enabled = false, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(stringResource(R.string.auth_web_sign_in_placeholder))
                }
            }
        }
    }
}

@StringRes
private fun Exception.authErrorMessage(): Int = when (this) {
    is SsoException.LoginFailed -> R.string.auth_credentials_rejected
    is SsoException.NeedImproveUserInfo -> R.string.auth_improve_user_info
    is SsoException.CaptchaRetrievalFailed -> R.string.auth_captcha_failed
    is SsoException.Network, is SsoException.SessionRequest, is SessionInitException -> R.string.auth_network_error
    is SsoException -> R.string.auth_service_error
    is SessionStorageException -> R.string.auth_storage_error
    else -> throw this
}
