package com.zhelearn.csustplanet.ui.profile

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.SnackbarMessage
import com.zhelearn.csustplanet.ui.components.centeredContentWidth
import com.zhelearn.csustplanet.ui.components.webview.WebView
import com.zhelearn.csustplanet.ui.components.webview.WebViewController
import com.zhelearn.csustplanet.ui.components.webview.WebViewControlsToolbar

private val surveyUri = "https://my.feishu.cn/share/base/form/shrcnmYT0Hn0MEWoV11cnfi7zHg"
    .toUri()
    .buildUpon()
    .appendQueryParameter("prefill_客户端平台", "Android")
    .build()
private const val EMAIL_URL = "mailto:developer@zhelearn.com"
private const val QQ_URL = "mqqapi://card/show_pslcard?src_type=internal&version=1&uin=125010161&key=&card_type=group&source=external"

@Composable
internal fun FeedbackScreen(onBack: () -> Unit, onOpenSurvey: () -> Unit) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var error by remember { mutableStateOf<Int?>(null) }
    SnackbarMessage(snackbar, error) { error = null }
    fun open(uri: String, action: String) {
        try { context.startActivity(Intent(action, uri.toUri())) }
        catch (_: ActivityNotFoundException) { error = R.string.feedback_no_app }
    }
    Scaffold(topBar = { PageTopAppBar(stringResource(R.string.profile_feedback), onBack) },
        snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .centeredContentWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.feedback_recommended), Modifier.padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleMedium)
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                ListItem(content = { Text(stringResource(R.string.feedback_survey)) },
                    supportingContent = { Text(stringResource(R.string.feedback_survey_description)) },
                    trailingContent = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null) },
                    modifier = Modifier.clickable(role = Role.Button, onClick = onOpenSurvey),
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent))
            }
            Text(stringResource(R.string.feedback_footer), Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.feedback_other), Modifier.padding(start = 4.dp, top = 16.dp),
                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column {
                    ListItem(content = { Text(stringResource(R.string.feedback_email)) },
                        leadingContent = { Icon(Icons.Outlined.Email, null, tint = MaterialTheme.colorScheme.primary) },
                        modifier = Modifier.clickable(role = Role.Button) { open(EMAIL_URL, Intent.ACTION_SENDTO) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent))
                    HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp))
                    ListItem(content = { Text(stringResource(R.string.feedback_qq)) },
                        leadingContent = { Icon(Icons.Outlined.Group, null, tint = MaterialTheme.colorScheme.tertiary) },
                        modifier = Modifier.clickable(role = Role.Button) { open(QQ_URL, Intent.ACTION_VIEW) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent))
                }
            }
        }
    }
}

@Composable
internal fun FeedbackSurveyScreen(onBack: () -> Unit) {
    val controller = remember { WebViewController() }
    Scaffold(topBar = { PageTopAppBar(stringResource(R.string.feedback_survey), onBack) { WebViewControlsToolbar(controller) } }) { padding ->
        WebView(surveyUri, controller, Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding))
    }
}
