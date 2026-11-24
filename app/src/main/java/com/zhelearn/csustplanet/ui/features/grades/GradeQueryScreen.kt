package com.zhelearn.csustplanet.ui.features.grades

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.grades.GradeRecord
import com.zhelearn.csustplanet.ui.auth.AuthUiState

@Composable
internal fun GradeQueryScreen(
    state: GradeQueryUiState,
    authState: AuthUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSearchTextChange: (String) -> Unit,
    onStartSelection: () -> Unit,
    onCancelSelection: () -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onToggleSelection: (String) -> Unit,
    onSignIn: () -> Unit,
    onOpenGrade: (String) -> Unit,
) {
    val account = authState.account
    val isCurrentAccount = account != null && account.username == state.username
    val results = state.results.takeIf { isCurrentAccount }
    val requiresSignIn = isCurrentAccount && state.requiresSignIn
    val errorRes = state.errorRes.takeIf { isCurrentAccount }
    Scaffold(
        topBar = {
            GradeTopBar(
                title = stringResource(R.string.feature_grades),
                onBack = onBack,
            ) {
                if (state.isSelectionMode) {
                    TextButton(onClick = onCancelSelection) { Text(stringResource(R.string.auth_cancel)) }
                    TextButton(onClick = onSelectAll) { Text(stringResource(R.string.grades_select_all)) }
                    TextButton(onClick = onClearSelection) { Text(stringResource(R.string.grades_select_none)) }
                } else {
                    IconButton(onClick = onStartSelection, enabled = results != null && !state.isLoading) {
                        Icon(Icons.Outlined.Checklist, contentDescription = stringResource(R.string.grades_select))
                    }
                    IconButton(
                        onClick = onRefresh,
                        enabled = isCurrentAccount && !requiresSignIn && !state.isLoading,
                    ) {
                        if (results != null && state.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.grades_refresh))
                        }
                    }
                }
            }
        },
    ) { padding ->
        val contentModifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
        when {
            account == null && authState.action != null -> GradeLoading(contentModifier)
            account == null -> GradeSignInPrompt(contentModifier, expired = false, onSignIn = onSignIn)
            else -> Column(contentModifier) {
                OutlinedTextField(
                    value = state.searchText,
                    onValueChange = onSearchTextChange,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    placeholder = { Text(stringResource(R.string.grades_search)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.searchText.isNotEmpty()) {
                            IconButton(onClick = { onSearchTextChange("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.grades_search_clear))
                            }
                        }
                    },
                    singleLine = true,
                )
                GradeStatisticsPanel(state.displayedStatistics.takeIf { isCurrentAccount })
                val bodyModifier = Modifier.weight(1f).fillMaxWidth()
                if (requiresSignIn) {
                    GradeSignInPrompt(
                        modifier = if (results == null) bodyModifier else Modifier.fillMaxWidth(),
                        expired = true,
                        onSignIn = onSignIn,
                    )
                }
                when {
                    results != null && results.semesters.isNotEmpty() -> {
                        if (errorRes != null) {
                            GradeStatus(errorRes, Modifier.fillMaxWidth(), isError = true)
                        }
                        if (state.filteredSemesters.isEmpty()) {
                            GradeStatus(R.string.grades_search_empty, bodyModifier, isError = false)
                        } else {
                            GradeList(
                                state.filteredSemesters, bodyModifier, state.isSelectionMode,
                                state.selectedCourseIds, onToggleSelection, onOpenGrade,
                            )
                        }
                    }
                    !isCurrentAccount || (results == null && state.isLoading) -> GradeLoading(bodyModifier)
                    !requiresSignIn || results != null -> GradeStatus(
                        errorRes ?: R.string.grades_empty,
                        bodyModifier,
                        isError = errorRes != null,
                    )
                }
            }
        }
    }
}

@Composable
private fun GradeLoading(modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun GradeSignInPrompt(modifier: Modifier, expired: Boolean, onSignIn: () -> Unit) {
    Box(modifier.padding(horizontal = 24.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(
                    if (expired) R.string.grades_session_expired else R.string.grades_sign_in_required,
                ),
                textAlign = TextAlign.Center,
            )
            FilledTonalButton(onClick = onSignIn) {
                Text(stringResource(R.string.profile_sign_in))
            }
        }
    }
}

@Composable
private fun GradeStatus(@StringRes message: Int, modifier: Modifier, isError: Boolean) {
    Box(modifier.padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(message),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            textAlign = TextAlign.Center,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GradeList(
    semesters: List<SemesterGrades>,
    modifier: Modifier,
    isSelectionMode: Boolean,
    selectedCourseIds: Set<String>,
    onToggleSelection: (String) -> Unit,
    onOpenGrade: (String) -> Unit,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(semesters, key = { it.semester }) { semester ->
            SemesterCard(semester, isSelectionMode, selectedCourseIds, onToggleSelection, onOpenGrade)
        }
    }
}

@Composable
private fun SemesterCard(
    semester: SemesterGrades,
    isSelectionMode: Boolean,
    selectedCourseIds: Set<String>,
    onToggleSelection: (String) -> Unit,
    onOpenGrade: (String) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    val expansion = stringResource(
        if (expanded) R.string.grades_semester_expanded else R.string.grades_semester_collapsed,
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { expanded = !expanded }
                .semantics { stateDescription = expansion }
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
            )
            Text(
                text = semester.semester,
                modifier = Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    pluralStringResource(R.plurals.grades_semester_courses, semester.grades.size, semester.grades.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.grades_semester_gpa, semester.gpa),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        AnimatedVisibility(visible = expanded) {
            Column {
                semester.grades.forEach { grade ->
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    GradeRow(grade, isSelectionMode, grade.courseId in selectedCourseIds) {
                        if (isSelectionMode) onToggleSelection(grade.courseId) else onOpenGrade(grade.courseName)
                    }
                }
            }
        }
    }
}

@Composable
private fun GradeRow(grade: GradeRecord, isSelectionMode: Boolean, selected: Boolean, onClick: () -> Unit) {
    val colors = gradeColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isSelectionMode) Modifier.toggleable(selected, role = Role.Checkbox) { onClick() }
                else Modifier.clickable(role = Role.Button, onClick = onClick))
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .background(
                color = if (isSelectionMode && selected) Color.Gray.copy(alpha = 0.2f) else Color.Transparent,
                shape = MaterialTheme.shapes.small,
            )
            .heightIn(min = 64.dp)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (grade.courseAttribute.isNotBlank()) {
                    val accent = MaterialTheme.colorScheme.primary
                    Text(
                        text = grade.courseAttribute,
                        modifier = Modifier
                            .background(accent.copy(alpha = 0.12f), MaterialTheme.shapes.extraSmall)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        color = accent,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                Text(text = grade.courseName, style = MaterialTheme.typography.titleMedium)
            }
            if (grade.groupName.isNotBlank()) {
                Text(
                    text = stringResource(R.string.grades_course_group, grade.groupName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                GradeMetric(R.string.grades_credit, grade.credit)
                GradeMetric(
                    label = R.string.grades_points,
                    value = grade.gradePoint,
                    valueColor = colors.point(grade.gradePoint),
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.grades_score, grade.grade),
                color = colors.score(grade.grade.toDouble()),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            if (!isSelectionMode) Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GradeMetric(
    @StringRes label: Int,
    value: Double,
    valueColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val style = MaterialTheme.typography.bodySmall
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(label),
            style = style,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.grades_one_decimal_value, value),
            style = style,
            color = valueColor,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
internal fun GradeDetailPlaceholderScreen(courseName: String, onBack: () -> Unit) {
    Scaffold(
        topBar = { GradeTopBar(title = stringResource(R.string.grades_detail), onBack = onBack) },
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(courseName, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Text(
                    text = stringResource(R.string.grades_detail_placeholder),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun GradeTopBar(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.auth_navigate_back),
                )
            }
        },
        actions = actions,
    )
}
