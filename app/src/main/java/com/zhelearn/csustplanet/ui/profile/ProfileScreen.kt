package com.zhelearn.csustplanet.ui.profile

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.request.ImageRequest
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.zhelearn.csustplanet.BuildConfig
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.ThemeMode
import com.zhelearn.csustplanet.data.auth.AuthState
import com.zhelearn.csustplanet.ui.appupdate.AppUpdateState
import com.zhelearn.csustplanet.ui.components.centeredContentWidth

private data class ProfileOption(
    @get:StringRes val titleRes: Int,
    val icon: ImageVector,
)

private val settingsOptions = listOf(
    ProfileOption(R.string.profile_appearance, Icons.Outlined.DarkMode),
    ProfileOption(R.string.profile_network, Icons.Outlined.Language),
    ProfileOption(R.string.profile_notifications, Icons.Outlined.Notifications),
)

private val supportOptions = listOf(
    ProfileOption(R.string.profile_about, Icons.Outlined.Info),
    ProfileOption(R.string.profile_check_update, Icons.Outlined.SystemUpdate),
    ProfileOption(R.string.profile_feedback, Icons.Outlined.Feedback),
    ProfileOption(R.string.profile_agreement, Icons.Outlined.Description),
)

@Composable
internal fun ProfileScreen(
    authState: AuthState,
    appUpdateState: AppUpdateState,
    onCheckAppUpdate: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenDetails: () -> Unit,
    onOpenNetwork: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenFeedback: () -> Unit,
    onOpenAgreement: () -> Unit,
    onOpenAbout: () -> Unit,
    onSignOut: () -> Unit,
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
        modifier = modifier.centeredContentWidth(),
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(key = R.string.profile_account) {
            AccountCard(authState, onOpenLogin, onOpenDetails, onSignOut)
        }
        item(key = R.string.profile_settings) {
            ProfileSection(R.string.profile_settings, settingsOptions) { option ->
                if (option.titleRes == R.string.profile_appearance) {
                    ProfileListItem(
                        option = option,
                        modifier = Modifier.clickable(role = Role.Button) { showThemePicker = true },
                        summaryRes = themeMode.labelRes,
                    )
                } else if (option.titleRes == R.string.profile_network) {
                    ProfileListItem(option, Modifier.clickable(role = Role.Button, onClick = onOpenNetwork))
                } else if (option.titleRes == R.string.profile_notifications) {
                    ProfileListItem(option, Modifier.clickable(role = Role.Button, onClick = onOpenNotifications))
                } else {
                    ProfileListItem(option)
                }
            }
        }
        item(key = R.string.profile_support) {
            ProfileSection(R.string.profile_support, supportOptions) { option ->
                if (option.titleRes == R.string.profile_about) {
                    ProfileListItem(option, Modifier.clickable(role = Role.Button, onClick = onOpenAbout))
                } else if (option.titleRes == R.string.profile_check_update) {
                    ProfileListItem(
                        option = option,
                        modifier = Modifier.clickable(enabled = !appUpdateState.checking, role = Role.Button, onClick = onCheckAppUpdate),
                        trailingContent = {
                            if (appUpdateState.checking) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                val label = appUpdateState.latestVersion?.let {
                                    stringResource(R.string.profile_new_version, it.versionName)
                                } ?: BuildConfig.VERSION_NAME
                                Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                    )
                } else if (option.titleRes == R.string.profile_feedback) {
                    ProfileListItem(option, Modifier.clickable(role = Role.Button, onClick = onOpenFeedback))
                } else if (option.titleRes == R.string.profile_agreement) {
                    ProfileListItem(option, Modifier.clickable(role = Role.Button, onClick = onOpenAgreement))
                } else {
                    ProfileListItem(option)
                }
            }
        }
    }
}

@Composable
private fun AccountCard(
    state: AuthState,
    onOpenLogin: () -> Unit,
    onOpenDetails: () -> Unit,
    onSignOut: () -> Unit,
) {
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    val account = state.account
    if (confirmSignOut && account != null) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text(stringResource(R.string.auth_sign_out)) },
            text = { Text(stringResource(R.string.auth_sign_out_confirmation)) },
            confirmButton = { TextButton(onClick = { confirmSignOut = false; onSignOut() }) {
                Text(stringResource(R.string.auth_sign_out), color = MaterialTheme.colorScheme.error)
            } },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text(stringResource(R.string.auth_cancel)) } },
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.profile_account_management),
            modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
            color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column {
                if (account != null) {
                    ListItem(
                        content = { Text("${account.name} ${account.username}") },
                        supportingContent = { Text(account.department, style = MaterialTheme.typography.bodySmall) },
                        leadingContent = { AccountAvatar(account.avatarUrl) },
                        trailingContent = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null) },
                        modifier = Modifier.clickable(enabled = !state.isSigningOut, role = Role.Button, onClick = onOpenDetails),
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                    HorizontalDivider(Modifier.padding(start = 16.dp, end = 16.dp))
                    ListItem(
                        content = { Text(stringResource(if (state.isSigningOut) R.string.auth_signing_out else R.string.auth_sign_out), color = MaterialTheme.colorScheme.error) },
                        leadingContent = { Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        modifier = Modifier.clickable(enabled = !state.isSigningOut, role = Role.Button) { confirmSignOut = true },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                } else if (state.isSigningIn || state.isSigningOut) {
                    ListItem(content = { Text(stringResource(if (state.isSigningOut) R.string.auth_signing_out else R.string.auth_signing_in)) },
                        leadingContent = { CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent))
                } else {
                    ListItem(content = { Text(stringResource(R.string.profile_sign_in)) },
                        leadingContent = { Icon(Icons.Outlined.PersonAdd, contentDescription = null) },
                        modifier = Modifier.clickable(role = Role.Button, onClick = onOpenLogin),
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent))
                }
                if (state.signOutFailed) {
                    Text(stringResource(R.string.auth_storage_error), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun AccountAvatar(avatarUrl: String?) {
    Surface(
        modifier = Modifier.size(40.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryFixed,
        contentColor = MaterialTheme.colorScheme.onPrimaryFixed,
    ) {
        if (avatarUrl == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(imageVector = Icons.Outlined.Person, contentDescription = null)
            }
        } else {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(avatarUrl)
                    .memoryCacheKey(avatarUrl.substringBefore("?"))
                    .diskCacheKey(avatarUrl.substringBefore("?"))
                    .build(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                error = { Icon(Icons.Outlined.Person, contentDescription = null, modifier = Modifier.padding(8.dp)) },
                loading = {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimaryFixed,
                            strokeWidth = 2.dp,
                        )
                    }
                },
            )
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
    trailingContent: @Composable () -> Unit = {
        Icon(imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
    },
) {
    ListItem(
        content = { Text(stringResource(option.titleRes)) },
        modifier = modifier,
        supportingContent = summaryRes?.let { { Text(stringResource(it)) } },
        leadingContent = { Icon(imageVector = option.icon, contentDescription = null) },
        trailingContent = trailingContent,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
