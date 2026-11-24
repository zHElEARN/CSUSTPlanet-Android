package com.zhelearn.csustplanet.ui.features

import androidx.annotation.StringRes
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource

@Composable
internal fun FeatureSnackbarMessage(
    hostState: SnackbarHostState,
    @StringRes messageRes: Int?,
    onMessageShown: () -> Unit,
) {
    val message = messageRes?.let { stringResource(it) } ?: return
    val onShown by rememberUpdatedState(onMessageShown)
    LaunchedEffect(hostState, message) {
        hostState.showSnackbar(message)
        onShown()
    }
}
