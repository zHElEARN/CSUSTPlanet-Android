package com.zhelearn.csustplanet.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.zhelearn.csustkit.ConnectionMode
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.auth.AuthState
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.SnackbarMessage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LoginScreen(state: AuthState, model: LoginViewModel, connectionMode: ConnectionMode, onBack: () -> Unit) {
    val pager = rememberPagerState(pageCount = { 2 })
    var webOpened by remember { mutableStateOf(false) }
    LaunchedEffect(pager.currentPage) { if (pager.currentPage == 1) webOpened = true }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val focus = LocalFocusManager.current
    val editable = !model.loading && !model.submitting && !state.isSigningIn && !state.isSigningOut && state.account == null
    val canSubmit = editable && !model.refreshing && model.username.isNotEmpty() && model.password.isNotEmpty() &&
        (!model.needsCaptcha || (model.captcha.isNotEmpty() && model.captchaImage != null))
    SnackbarMessage(snackbar, model.error, model::clearError)
    Scaffold(
        topBar = { PageTopAppBar(title = stringResource(R.string.auth_title), onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
                listOf(R.string.auth_account_tab, R.string.auth_web_tab).forEachIndexed { index, label ->
                    SegmentedButton(selected = pager.currentPage == index, onClick = { focus.clearFocus(); scope.launch { pager.animateScrollToPage(index) } },
                        shape = SegmentedButtonDefaults.itemShape(index, 2)) { Text(stringResource(label)) }
                }
            }
            HorizontalPager(state = pager, modifier = Modifier.weight(1f).clipToBounds(), beyondViewportPageCount = 1) { page ->
                if (page == 0) AccountLoginContent(model, editable, canSubmit)
                else if (webOpened && !model.loading) SsoBrowser(model.username, model.password, connectionMode, model::browserSuccess)
            }
        }
    }
}

@Composable
private fun AccountLoginContent(model: LoginViewModel, editable: Boolean, canSubmit: Boolean) {
    var showPassword by remember { mutableStateOf(false) }
    var wasFocused by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val submit = { focus.clearFocus(); model.submit() }
    Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.auth_account_information), style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(value = model.username, onValueChange = model::changeUsername,
                modifier = Modifier.fillMaxWidth().onFocusChanged {
                    val lost = wasFocused && !it.isFocused
                    wasFocused = it.isFocused
                    if (lost) model.checkCaptcha()
                }, label = { Text(stringResource(R.string.auth_username)) }, singleLine = true, enabled = editable,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next))
            if (model.needsCaptcha) {
                CaptchaFields(rememberCaptchaBitmap(model.captchaImage), model.captcha, editable && !model.refreshing,
                    model::changeCaptcha, model::refreshCaptcha, submit)
            }
            OutlinedTextField(value = model.password, onValueChange = model::changePassword, modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.auth_password)) }, singleLine = true, enabled = editable,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = { IconButton(onClick = { showPassword = !showPassword }, enabled = editable) {
                    Icon(if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = stringResource(if (showPassword) R.string.auth_hide_password else R.string.auth_show_password))
                } }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }))
            Text(stringResource(R.string.auth_credential_notice), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = submit, enabled = canSubmit, modifier = Modifier.fillMaxWidth()) {
                if (model.submitting) CircularProgressIndicator(Modifier.padding(end = 8.dp).size(22.dp), strokeWidth = 2.dp)
                Text(stringResource(if (model.submitting) R.string.auth_signing_in else R.string.auth_sign_in))
            }
        }
    }
}
