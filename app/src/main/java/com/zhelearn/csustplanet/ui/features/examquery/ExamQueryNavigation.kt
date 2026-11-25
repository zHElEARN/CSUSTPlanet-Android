package com.zhelearn.csustplanet.ui.features.examquery

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.webview.WebView
import com.zhelearn.csustplanet.ui.components.webview.WebViewController
import com.zhelearn.csustplanet.ui.components.webview.WebViewControlsToolbar
import kotlinx.serialization.Serializable

@Serializable
internal enum class ExamQueryType(@get:StringRes val titleRes: Int, val url: String) {
    Cet(R.string.feature_cet, "https://cjcx.neea.edu.cn/html1/folder/21033/653-1.htm"),
    Mandarin(R.string.feature_mandarin, "https://zwfw.moe.gov.cn/mandarin/"),
    Ncre(R.string.feature_ncre, "https://cjcx.neea.edu.cn/html1/folder/22014/5490-1.htm"),
}

@Serializable
internal data class ExamQueryRoute(val type: ExamQueryType) : NavKey

internal fun EntryProviderScope<NavKey>.examQueryEntry(onBack: () -> Unit) {
    entry<ExamQueryRoute> { route -> ExamQueryScreen(route.type, onBack) }
}

@Composable
private fun ExamQueryScreen(type: ExamQueryType, onBack: () -> Unit) {
    val controller = remember(type) { WebViewController() }
    val url = remember(type) { type.url.toUri() }
    Scaffold(topBar = {
        PageTopAppBar(title = stringResource(type.titleRes), onBack = onBack) {
            WebViewControlsToolbar(controller)
        }
    }) { padding ->
        WebView(url, controller, Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding))
    }
}
