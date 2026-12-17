package com.zhelearn.csustplanet.ui.auth

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mikepenz.markdown.m3.Markdown
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.appMarkdownTypography
import com.zhelearn.csustplanet.ui.components.centeredContentWidth

@Composable
internal fun LoginHelpScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val content = remember(context) {
        context.assets.open("login_help.md").bufferedReader().use { it.readText() }
    }
    Scaffold(topBar = { PageTopAppBar(stringResource(R.string.auth_login_help_title), onBack) }) { padding ->
        Markdown(
            content = content,
            modifier = Modifier.fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .centeredContentWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            typography = appMarkdownTypography(),
        )
    }
}
