package com.zhelearn.csustplanet.ui.auth

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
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
import com.zhelearn.csustplanet.R

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun LoginScreen(
    state: AuthUiState,
    onBack: () -> Unit,
    onSignIn: (String, String) -> Unit,
    onSubmitCaptcha: (String) -> Unit,
    onRefreshCaptcha: () -> Unit,
    onUseAnotherAccount: () -> Unit,
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    val captcha = state.captcha
    var answer by remember(captcha) { mutableStateOf("") }
    val captchaBitmap = remember(captcha?.image) {
        captcha?.image?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }
    val canEdit = state.action == null && state.account == null
    val canSubmit = canEdit && if (captcha != null) {
        captchaBitmap != null && answer.isNotEmpty()
    } else {
        username.isNotEmpty() && password.isNotEmpty()
    }
    val focusManager = LocalFocusManager.current
    val submit = {
        if (canSubmit) {
            focusManager.clearFocus()
            if (captcha == null) onSignIn(username, password) else onSubmitCaptcha(answer)
        }
    }

    LaunchedEffect(captcha, state.account) {
        if (captcha != null || state.account != null) {
            password = ""
            showPassword = false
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
                    value = captcha?.username ?: username,
                    onValueChange = { username = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.auth_username)) },
                    singleLine = true,
                    enabled = canEdit,
                    readOnly = captcha != null,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
                )

                if (captcha == null) {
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
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (captchaBitmap != null) {
                            Image(
                                bitmap = captchaBitmap,
                                contentDescription = stringResource(R.string.auth_captcha_image),
                                modifier = Modifier.height(48.dp).weight(1f, fill = false),
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.auth_captcha_refresh_prompt),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        TextButton(onClick = onRefreshCaptcha, enabled = canEdit) {
                            Text(stringResource(R.string.auth_refresh_captcha))
                        }
                    }
                    OutlinedTextField(
                        value = answer,
                        onValueChange = { answer = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.auth_captcha)) },
                        singleLine = true,
                        enabled = canEdit && captchaBitmap != null,
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                    )
                }

                state.failure?.let {
                    Text(
                        text = stringResource(it.messageRes),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Button(onClick = submit, enabled = canSubmit, modifier = Modifier.fillMaxWidth()) {
                    if (state.action != null) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(end = 8.dp).size(22.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                    val buttonLabel = when (state.action) {
                        AuthAction.Restore -> R.string.auth_restoring
                        AuthAction.SignIn -> R.string.auth_signing_in
                        AuthAction.RefreshCaptcha -> R.string.auth_refreshing_captcha
                        else -> R.string.auth_sign_in
                    }
                    Text(stringResource(buttonLabel))
                }
                if (captcha != null) {
                    TextButton(onClick = onUseAnotherAccount, enabled = canEdit) {
                        Text(stringResource(R.string.auth_use_another_account))
                    }
                }
                TextButton(onClick = {}, enabled = false, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(stringResource(R.string.auth_web_sign_in_placeholder))
                }
            }
        }
    }
}
