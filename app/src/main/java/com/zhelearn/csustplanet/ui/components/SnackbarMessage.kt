package com.zhelearn.csustplanet.ui.components

import androidx.annotation.StringRes
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource

internal data class ErrorMessage(
    val detail: String?,
    @param:StringRes val fallbackRes: Int,
    @param:StringRes val contextRes: Int? = null,
)

internal fun Throwable.toErrorMessage(
    @StringRes fallbackRes: Int,
    @StringRes contextRes: Int? = null,
): ErrorMessage = ErrorMessage(localizedMessage?.takeIf { it.isNotBlank() }, fallbackRes, contextRes)

@Composable
internal fun SnackbarMessage(
    hostState: SnackbarHostState,
    error: ErrorMessage?,
    onMessageShown: () -> Unit,
) {
    if (error == null) return
    val detail = error.detail ?: stringResource(error.fallbackRes)
    val message = if (error.contextRes != null) stringResource(error.contextRes, detail) else detail
    SnackbarMessage(hostState, message, onMessageShown)
}

@Composable
internal fun SnackbarMessage(
    hostState: SnackbarHostState,
    @StringRes messageRes: Int?,
    onMessageShown: () -> Unit,
) {
    SnackbarMessage(hostState, messageRes?.let { stringResource(it) }, onMessageShown)
}

@Composable
internal fun SnackbarMessage(
    hostState: SnackbarHostState,
    message: String?,
    onMessageShown: () -> Unit,
) {
    if (message == null) return
    val onShown by rememberUpdatedState(onMessageShown)
    LaunchedEffect(hostState, message) {
        hostState.showSnackbar(message)
        onShown()
    }
}
