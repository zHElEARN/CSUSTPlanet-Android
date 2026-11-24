package com.zhelearn.csustplanet.ui.profile

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.ThemeMode

private data class ProfileOption(
    @get:StringRes val titleRes: Int,
    val icon: ImageVector,
)

private val settingsOptions = listOf(
    ProfileOption(R.string.profile_appearance, Icons.Outlined.DarkMode),
    ProfileOption(R.string.profile_network, Icons.Outlined.Language),
    ProfileOption(R.string.profile_background_tasks, Icons.Outlined.Sync),
    ProfileOption(R.string.profile_notifications, Icons.Outlined.Notifications),
    ProfileOption(R.string.profile_widgets, Icons.Outlined.Widgets),
)

private val supportOptions = listOf(
    ProfileOption(R.string.profile_about, Icons.Outlined.Info),
    ProfileOption(R.string.profile_feedback, Icons.Outlined.Feedback),
    ProfileOption(R.string.profile_agreement, Icons.Outlined.Description),
)

@Composable
internal fun ProfileScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showThemePicker by rememberSaveable { mutableStateOf(false) }

    if (showThemePicker) {
        ThemePickerDialog(
            themeMode = themeMode,
            onThemeModeChange = { selectedMode ->
                showThemePicker = false
                onThemeModeChange(selectedMode)
            },
            onDismiss = { showThemePicker = false },
        )
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(key = R.string.profile_account) {
            AccountCard()
        }
        item(key = R.string.profile_settings) {
            ProfileSection(R.string.profile_settings, settingsOptions) { option ->
                if (option.titleRes == R.string.profile_appearance) {
                    ProfileListItem(
                        option = option,
                        modifier = Modifier.clickable(role = Role.Button) { showThemePicker = true },
                        summaryRes = themeMode.labelRes,
                    )
                } else {
                    ProfileListItem(option)
                }
            }
        }
        item(key = R.string.profile_support) {
            ProfileSection(R.string.profile_support, supportOptions)
        }
    }
}

@Composable
private fun AccountCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryFixed,
                    contentColor = MaterialTheme.colorScheme.onPrimaryFixed,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(imageVector = Icons.Outlined.Person, contentDescription = null)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.profile_account),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = stringResource(R.string.profile_signed_out),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Surface(
                shape = ButtonDefaults.shape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Text(
                    text = stringResource(R.string.profile_sign_in),
                    modifier = Modifier.padding(ButtonDefaults.ContentPadding),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun ProfileSection(
    @StringRes titleRes: Int,
    options: List<ProfileOption>,
    itemContent: @Composable (ProfileOption) -> Unit = { ProfileListItem(it) },
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(titleRes),
            modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleMedium,
        )
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column {
                options.forEachIndexed { index, option ->
                    if (index > 0) {
                        HorizontalDivider(modifier = Modifier.padding(start = 56.dp, end = 16.dp))
                    }
                    itemContent(option)
                }
            }
        }
    }
}

@Composable
private fun ProfileListItem(
    option: ProfileOption,
    modifier: Modifier = Modifier,
    @StringRes summaryRes: Int? = null,
) {
    ListItem(
        headlineContent = { Text(stringResource(option.titleRes)) },
        modifier = modifier,
        supportingContent = summaryRes?.let { { Text(stringResource(it)) } },
        leadingContent = { Icon(imageVector = option.icon, contentDescription = null) },
        trailingContent = {
            Icon(imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
