package com.zhelearn.csustplanet.ui.components.webview

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.zhelearn.csustplanet.R

@Composable
internal fun WebViewControlsToolbar(controller: WebViewController) {
    IconButton(onClick = controller::goBack, enabled = controller.canGoBack) {
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, stringResource(R.string.web_view_previous))
    }
    IconButton(onClick = controller::goForward, enabled = controller.canGoForward) {
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, stringResource(R.string.web_view_next))
    }
    IconButton(onClick = controller::reload, enabled = controller.canReload) {
        Icon(Icons.Outlined.Refresh, stringResource(R.string.web_view_refresh))
    }
}
