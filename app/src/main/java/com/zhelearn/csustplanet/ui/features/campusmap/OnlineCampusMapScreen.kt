package com.zhelearn.csustplanet.ui.features.campusmap

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.webview.WebView
import com.zhelearn.csustplanet.ui.components.webview.WebViewController
import com.zhelearn.csustplanet.ui.components.webview.WebViewControlsToolbar

private const val ONLINE_CAMPUS_MAP_URL = "https://gis.csust.edu.cn/cmipsh5/#/"

@Composable
internal fun OnlineCampusMapScreen(onBack: () -> Unit) {
    val controller = remember { WebViewController() }
    val uri = remember { ONLINE_CAMPUS_MAP_URL.toUri() }
    Scaffold(
        topBar = {
            PageTopAppBar(
                title = stringResource(R.string.campus_map_online_map),
                onBack = onBack,
            ) {
                WebViewControlsToolbar(controller)
            }
        },
    ) { padding ->
        WebView(
            url = uri,
            controller = controller,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding),
        )
    }
}
