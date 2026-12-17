package com.zhelearn.csustplanet.ui.profile

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.pm.PackageInfoCompat
import com.mikepenz.markdown.m3.Markdown
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.appMarkdownTypography
import com.zhelearn.csustplanet.ui.components.centeredContentWidth
import java.io.IOException

@Composable
internal fun AboutScreen(onBack: () -> Unit, onOpenLicenses: () -> Unit, onOpenContributors: () -> Unit) {
    val context = LocalContext.current
    val hdrImage = remember(context) {
        context.assets.open("about_icon_hdr.jpg").use { BitmapFactory.decodeStream(it) }
    }
    val sdrImage = remember(context) {
        context.assets.open("about_icon_sdr.png").use { BitmapFactory.decodeStream(it) }
    }
    val about = remember(context) {
        try { context.assets.open("about.md").bufferedReader().use { it.readText() } }
        catch (_: IOException) { null }
    }
    val packageInfo = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0) }
    val isDebug = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    val window = (context as? Activity)?.window
    DisposableEffect(window, hdrImage) {
        val previous = window?.colorMode
        if (Build.VERSION.SDK_INT >= 34 && hdrImage != null && hdrImage.hasGainmap()) {
            window?.colorMode = ActivityInfo.COLOR_MODE_HDR
        }
        onDispose { if (previous != null) window.colorMode = previous }
    }
    Scaffold(topBar = { PageTopAppBar(stringResource(R.string.about_title), onBack) }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .centeredContentWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (hdrImage != null && sdrImage != null) {
                        AndroidView(factory = { ctx -> HdrIconView(ctx, sdrImage, hdrImage).apply {
                            contentDescription = ctx.getString(R.string.app_name)
                        } }, modifier = Modifier.size(158.dp))
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                        Text(stringResource(R.string.about_version, packageInfo.versionName.orEmpty(), PackageInfoCompat.getLongVersionCode(packageInfo)),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(stringResource(if (isDebug) R.string.about_debug else R.string.about_release),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (about != null) Markdown(about, modifier = Modifier.fillMaxWidth(), typography = appMarkdownTypography())
            else Text(stringResource(R.string.about_load_error))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.about_more), Modifier.padding(horizontal = 4.dp),
                    color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column {
                        ListItem(modifier = Modifier.clickable(role = Role.Button, onClick = onOpenLicenses),
                            content = { Text(stringResource(R.string.about_open_source)) },
                            trailingContent = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent))
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        ListItem(modifier = Modifier.clickable(role = Role.Button, onClick = onOpenContributors),
                            content = { Text(stringResource(R.string.about_contributors)) },
                            trailingContent = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent))
                    }
                }
            }
        }
    }
}
