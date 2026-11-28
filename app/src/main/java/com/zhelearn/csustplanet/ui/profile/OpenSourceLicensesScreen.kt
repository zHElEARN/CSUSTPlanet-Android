package com.zhelearn.csustplanet.ui.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.licenses.OpenSourceLicense
import com.zhelearn.csustplanet.ui.components.CenteredLoadingIndicator
import com.zhelearn.csustplanet.ui.components.EmptyState
import com.zhelearn.csustplanet.ui.components.LabelValueRow
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.centeredContentWidth

@Composable
internal fun OpenSourceLicensesScreen(state: LicensesState, onBack: () -> Unit, onOpen: (String) -> Unit) {
    Scaffold(topBar = { PageTopAppBar(stringResource(R.string.about_open_source), onBack) }) { padding ->
        val contentModifier = Modifier.fillMaxSize()
            .padding(padding)
            .consumeWindowInsets(padding)
            .centeredContentWidth()
        when (state) {
            LicensesState.Loading -> CenteredLoadingIndicator(contentModifier)
            LicensesState.Error -> EmptyState(R.string.licenses_load_error, contentModifier)
            is LicensesState.Loaded -> LazyColumn(
                modifier = contentModifier,
            ) {
                item {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(R.string.licenses_description_title), style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary)
                        LabelValueRow(stringResource(R.string.licenses_count), state.licenses.size.toString())
                        Text(stringResource(R.string.licenses_description), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(stringResource(R.string.licenses_list_title), style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary)
                    }
                }
                if (state.licenses.isEmpty()) {
                    item { Text(stringResource(R.string.licenses_empty), Modifier.padding(16.dp)) }
                }
                items(state.licenses, key = { it.id }) { license ->
                    val subtitle = license.licenses.map { it.name }.distinct().joinToString(" / ")
                    val missingBody = license.licenses.isEmpty() || license.licenses.any { it.text.isNullOrBlank() }
                    ListItem(
                        modifier = Modifier.clickable(role = Role.Button) { onOpen(license.id) },
                        headlineContent = { Text(license.name) },
                        supportingContent = {
                            Text(if (missingBody) stringResource(R.string.licenses_missing_body) else subtitle,
                                color = if (missingBody) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        trailingContent = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun OpenSourceLicenseDetailScreen(state: LicensesState, id: String, onBack: () -> Unit) {
    val license = (state as? LicensesState.Loaded)?.licenses?.firstOrNull { it.id == id }
    Scaffold(topBar = { PageTopAppBar(license?.name ?: stringResource(R.string.about_open_source), onBack) }) { padding ->
        when (state) {
            LicensesState.Loading -> CenteredLoadingIndicator(Modifier.fillMaxSize().padding(padding))
            LicensesState.Error -> EmptyState(R.string.licenses_load_error, Modifier.fillMaxSize().padding(padding))
            is LicensesState.Loaded -> if (license == null) {
                EmptyState(R.string.licenses_not_found, Modifier.fillMaxSize().padding(padding))
            } else {
                LicenseDetails(license, Modifier.padding(padding).consumeWindowInsets(padding))
            }
        }
    }
}

@Composable
private fun LicenseDetails(license: OpenSourceLicense, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(R.string.licenses_project_info), style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary)
        LabelValueRow(stringResource(R.string.licenses_project_name), license.name)
        val names = license.licenses.map { it.name }.distinct().joinToString(" / ")
        if (names.isNotBlank()) LabelValueRow(stringResource(R.string.licenses_type), names)
        Text(stringResource(R.string.licenses_full_text), style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary)
        if (license.licenses.isEmpty()) {
            Text(stringResource(R.string.licenses_missing_body), color = MaterialTheme.colorScheme.error)
        }
        license.licenses.forEach { text ->
            if (license.licenses.size > 1) Text(text.name, style = MaterialTheme.typography.titleSmall)
            if (text.text.isNullOrBlank()) {
                Text(stringResource(R.string.licenses_missing_body), color = MaterialTheme.colorScheme.error)
            } else {
                SelectionContainer {
                    Text(text.text, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}
