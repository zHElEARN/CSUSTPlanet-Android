package com.zhelearn.csustplanet.ui.profile

import android.content.ActivityNotFoundException
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.mikepenz.markdown.annotator.annotatorSettings
import com.mikepenz.markdown.annotator.buildMarkdownAnnotatedString
import com.mikepenz.markdown.model.markdownAnnotator
import org.intellij.markdown.MarkdownElementTypes
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownTypography
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.SnackbarMessage
import java.io.IOException

@Composable
internal fun UserAgreementScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val agreement = remember(context) {
        try { context.assets.open("user_agreement.md").bufferedReader().use { it.readText() } }
        catch (_: IOException) { null }
    }
    val snackbar = remember { SnackbarHostState() }
    var error by remember { mutableStateOf<Int?>(null) }
    val uriHandler = LocalUriHandler.current
    val safeUriHandler = remember(uriHandler) {
        object : UriHandler {
            override fun openUri(uri: String) {
                try { uriHandler.openUri(uri) }
                catch (_: IllegalArgumentException) { error = R.string.feedback_no_app }
                catch (_: ActivityNotFoundException) { error = R.string.feedback_no_app }
            }
        }
    }
    SnackbarMessage(snackbar, error) { error = null }
    Scaffold(topBar = { PageTopAppBar(stringResource(R.string.profile_agreement), onBack) },
        snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        val modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
            .verticalScroll(rememberScrollState()).padding(16.dp)
        if (agreement != null) CompositionLocalProvider(LocalUriHandler provides safeUriHandler) {
            val typography = markdownTypography(
                h1 = MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold),
                h2 = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
            )
            val defaultSettings = annotatorSettings(
                linkTextSpanStyle = typography.textLink,
                codeSpanStyle = SpanStyle(),
                highlightSpanStyle = SpanStyle(),
                annotator = markdownAnnotator(),
                referenceLinkHandler = null,
            )
            val highlightBold = markdownAnnotator { content, node ->
                if (node.type == MarkdownElementTypes.STRONG) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, background = Color.Yellow.copy(alpha = 0.3f)))
                    buildMarkdownAnnotatedString(content, node, defaultSettings)
                    pop()
                    true
                } else false
            }
            Markdown(
                agreement,
                annotator = highlightBold,
                modifier = modifier,
                typography = typography,
            )
        }
        else Text(stringResource(R.string.agreement_load_error), modifier)
    }
}
