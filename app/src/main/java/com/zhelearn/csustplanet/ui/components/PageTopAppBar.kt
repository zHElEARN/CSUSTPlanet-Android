package com.zhelearn.csustplanet.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.res.stringResource
import com.zhelearn.csustplanet.R

internal val LocalPageBackButtonVisible = staticCompositionLocalOf { true }

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun PageTopAppBar(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = { AppBarTitle(title, subtitle) },
        navigationIcon = {
            if (LocalPageBackButtonVisible.current) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.auth_navigate_back),
                    )
                }
            }
        },
        actions = actions,
    )
}

@Composable
internal fun AppBarTitle(title: String, subtitle: String? = null) {
    Column {
        Text(title)
        if (subtitle != null) {
            Text(
                text = subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}
