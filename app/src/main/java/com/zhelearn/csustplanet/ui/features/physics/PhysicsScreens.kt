package com.zhelearn.csustplanet.ui.features.physics

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.*

@Composable
private fun PhysicsListFrame(title: String, subtitle: String, isEmpty: Boolean, loading: Boolean, message: String?,
    onBack: () -> Unit, refresh: () -> Unit, clear: () -> Unit, login: () -> Unit, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    val host = remember { SnackbarHostState() }
    SnackbarMessage(host, message, clear)
    Scaffold(topBar = {
        PageTopAppBar(title, onBack, subtitle) {
            TextButton(onClick = login) { Text(stringResource(R.string.physics_login)) }
            IconButton(onClick = refresh, enabled = !loading) { Icon(Icons.Outlined.Refresh, stringResource(R.string.physics_query)) }
        }
    }, snackbarHost = { SnackbarHost(host) }) { padding ->
        val modifier = Modifier.fillMaxSize()
            .padding(padding)
            .consumeWindowInsets(padding)
            .centeredContentWidth()
        if (isEmpty && loading) CenteredLoadingIndicator(modifier)
        else RefreshableContent(loading, refresh, modifier) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
        }
    }
}

@Composable
internal fun PhysicsScheduleScreen(state: PhysicsScheduleState, onBack: () -> Unit, refresh: () -> Unit, clear: () -> Unit, login: () -> Unit) {
    val courses = state.cache?.value.orEmpty()
    PhysicsListFrame(stringResource(R.string.physics_schedule_title), stringResource(R.string.physics_schedule_count, courses.size),
        state.cache == null, state.loading, state.message, onBack, refresh, clear, login) {
        if (courses.isEmpty()) item { EmptyState(stringResource(R.string.physics_schedule_empty), stringResource(R.string.physics_schedule_empty_description), Modifier.fillParentMaxSize()) }
        items(courses, key = { it.id }) { PhysicsScheduleCard(it) }
    }
}

@Composable
internal fun PhysicsGradesScreen(state: PhysicsGradesState, onBack: () -> Unit, refresh: () -> Unit, clear: () -> Unit, login: () -> Unit) {
    val grades = state.grades.orEmpty()
    PhysicsListFrame(stringResource(R.string.physics_grades_title), stringResource(R.string.physics_grades_count, grades.size),
        state.grades == null, state.loading, state.message, onBack, refresh, clear, login) {
        if (grades.isEmpty()) item { EmptyState(stringResource(R.string.physics_grades_empty), stringResource(R.string.physics_grades_empty_description), Modifier.fillParentMaxSize()) }
        items(grades) { PhysicsGradeCard(it) }
    }
}

@Composable
internal fun PhysicsLoginScreen(state: PhysicsLoginState, username: (String) -> Unit, password: (String) -> Unit,
    login: () -> Unit, clear: () -> Unit, onBack: () -> Unit) {
    BackHandler { onBack() }
    var visible by rememberSaveable { mutableStateOf(false) }
    val host = remember { SnackbarHostState() }
    SnackbarMessage(host, state.message, clear)
    LaunchedEffect(state.completed) { if (state.completed) onBack() }
    Scaffold(topBar = { PageTopAppBar(stringResource(R.string.physics_login_title), onBack) }, snackbarHost = { SnackbarHost(host) }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .centeredContentWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.physics_login_information), style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(state.username, username, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.physics_username)) }, singleLine = true,
                enabled = !state.loading, keyboardOptions = KeyboardOptions(autoCorrectEnabled = false))
            OutlinedTextField(state.password, password, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.auth_password)) }, singleLine = true,
                enabled = !state.loading, visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), trailingIcon = {
                    IconButton(onClick = { visible = !visible }) { Icon(if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        stringResource(if (visible) R.string.auth_hide_password else R.string.auth_show_password)) }
                })
            Text(stringResource(R.string.physics_login_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = login, enabled = !state.loading && state.username.isNotEmpty() && state.password.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                if (state.loading) CircularProgressIndicator(Modifier.padding(end = 8.dp).size(20.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.physics_login))
            }
        }
    }
}
