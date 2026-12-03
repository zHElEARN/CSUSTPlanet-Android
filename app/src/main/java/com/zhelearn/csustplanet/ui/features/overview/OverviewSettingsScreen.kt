package com.zhelearn.csustplanet.ui.features.overview

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.overview.OverviewCard
import com.zhelearn.csustplanet.ui.components.CenteredLoadingIndicator
import com.zhelearn.csustplanet.ui.components.EmptyState
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.SnackbarMessage
import com.zhelearn.csustplanet.ui.components.centeredContentWidth
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
internal fun OverviewSettingsScreen(
    state: OverviewSettingsState,
    onBack: () -> Unit,
    onOrder: (List<OverviewCard>) -> Unit,
    onCardHidden: (OverviewCard, Boolean) -> Unit,
    onAutoSortEnabled: (Boolean) -> Unit,
    onGradeHidden: (Boolean) -> Unit,
    onDormHidden: (Boolean) -> Unit,
    onReset: () -> Unit,
    onClearError: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    var showReset by rememberSaveable { mutableStateOf(false) }
    SnackbarMessage(snackbar, R.string.overview_settings_save_error.takeIf { state.saveFailed }, onClearError)
    if (showReset) {
        AlertDialog(
            onDismissRequest = { showReset = false },
            title = { Text(stringResource(R.string.overview_settings_reset)) },
            text = { Text(stringResource(R.string.overview_settings_reset_message)) },
            confirmButton = { TextButton(onClick = { showReset = false; onReset() }) { Text(stringResource(R.string.overview_settings_restore)) } },
            dismissButton = { TextButton(onClick = { showReset = false }) { Text(stringResource(R.string.auth_cancel)) } },
        )
    }
    Scaffold(topBar = { PageTopAppBar(stringResource(R.string.overview_settings_title), onBack) },
        snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        val modifier = Modifier.fillMaxSize()
            .padding(padding)
            .consumeWindowInsets(padding)
            .centeredContentWidth()
        val settings = state.settings
        if (settings == null) {
            if (state.readFailed) EmptyState(R.string.overview_settings_read_error, modifier)
            else CenteredLoadingIndicator(modifier)
        } else {
            var order by remember { mutableStateOf(settings.order) }
            var dragging by remember { mutableStateOf(false) }
            val haptic = LocalHapticFeedback.current
            val listState = rememberLazyListState()
            LaunchedEffect(settings.order, state.saveFailed) {
                if (!dragging) order = settings.order
            }
            val reorderState = rememberReorderableLazyListState(listState) { from, to ->
                val fromIndex = order.indexOfFirst { "card:${it.id}" == from.key }
                val toIndex = order.indexOfFirst { "card:${it.id}" == to.key }
                if (fromIndex >= 0 && toIndex >= 0 && fromIndex != toIndex) {
                    order = order.move(fromIndex, toIndex)
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                }
            }
            LazyColumn(modifier, state = listState, contentPadding = PaddingValues(16.dp)) {
                item(key = "order-header") {
                    Text(stringResource(R.string.overview_settings_order), Modifier.padding(bottom = 12.dp),
                        color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
                }
                items(order, key = { "card:${it.id}" }) { card ->
                    ReorderableItem(reorderState, key = "card:${card.id}", enabled = !state.saving) { isDragging ->
                        val index = order.indexOf(card)
                        val isHidden = card in settings.hiddenCards
                        val title = stringResource(card.titleRes())
                        val moveUp = stringResource(R.string.overview_settings_move_up, title)
                        val moveDown = stringResource(R.string.overview_settings_move_down, title)
                        val toggleDescription = stringResource(
                            if (isHidden) R.string.overview_settings_show_card else R.string.overview_settings_hide_card,
                            title,
                        )
                        val contentColor = if (isHidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                        val elevation by animateDpAsState(if (isDragging) 6.dp else 0.dp, label = "drag elevation")
                        val shape = when (index) {
                            0 -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                            order.lastIndex -> RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
                            else -> RoundedCornerShape(0.dp)
                        }
                        Surface(modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                            customActions = buildList {
                                if (!state.saving && !dragging && index > 0) add(CustomAccessibilityAction(moveUp) {
                                    val updated = order.move(index, index - 1)
                                    order = updated
                                    onOrder(updated)
                                    true
                                })
                                if (!state.saving && !dragging && index < order.lastIndex) add(CustomAccessibilityAction(moveDown) {
                                    val updated = order.move(index, index + 1)
                                    order = updated
                                    onOrder(updated)
                                    true
                                })
                            }
                        }, shape = shape, color = MaterialTheme.colorScheme.surfaceContainerLow, shadowElevation = elevation) {
                            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(title, Modifier.weight(1f), color = contentColor, style = MaterialTheme.typography.bodyLarge)
                                IconButton(
                                    onClick = { onCardHidden(card, !isHidden) },
                                    enabled = !state.saving && !dragging,
                                ) {
                                    Icon(
                                        imageVector = if (isHidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = toggleDescription,
                                        tint = contentColor,
                                    )
                                }
                                IconButton(onClick = {}, enabled = !state.saving, modifier = Modifier
                                    .draggableHandle(
                                        onDragStarted = { dragging = true; haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) },
                                        onDragStopped = {
                                            dragging = false
                                            haptic.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                            if (order != settings.order) onOrder(order)
                                        },
                                    ).clearAndSetSemantics {}) {
                                    Icon(Icons.Outlined.DragHandle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                item(key = "order-hint") {
                    Text(stringResource(R.string.overview_settings_order_hint), Modifier.padding(top = 12.dp),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                item(key = "layout") {
                    Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            stringResource(R.string.overview_settings_layout),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                            SettingsSwitch(
                                label = stringResource(R.string.overview_settings_auto_sort),
                                checked = settings.autoSortEnabled,
                                enabled = !state.saving && !dragging,
                                onChange = onAutoSortEnabled,
                            )
                        }
                        Text(
                            stringResource(R.string.overview_settings_auto_sort_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item(key = "privacy-header") {
                    Text(stringResource(R.string.overview_settings_privacy), Modifier.padding(top = 20.dp, bottom = 12.dp),
                        color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
                }
                item(key = "privacy-switches") {
                    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Column {
                            SettingsSwitch(stringResource(R.string.overview_settings_hide_grades), settings.gradeHidden, !state.saving && !dragging, onGradeHidden)
                            SettingsSwitch(stringResource(R.string.overview_settings_hide_dorm), settings.dormHidden, !state.saving && !dragging, onDormHidden)
                        }
                    }
                }
                item(key = "privacy-hint") {
                    Text(stringResource(R.string.overview_settings_privacy_hint), Modifier.padding(top = 12.dp),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                item(key = "reset") {
                    TextButton(onClick = { showReset = true }, enabled = !state.saving && !dragging, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        Text(stringResource(R.string.overview_settings_reset), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitch(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
        .padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

private fun List<OverviewCard>.move(from: Int, to: Int): List<OverviewCard> = toMutableList().apply { add(to, removeAt(from)) }

private fun OverviewCard.titleRes(): Int = when (this) {
    OverviewCard.Course -> R.string.overview_my_schedule
    OverviewCard.Grade -> R.string.feature_grades
    OverviewCard.Dorm -> R.string.overview_dorm_title
    OverviewCard.Assignments -> R.string.feature_assignments
    OverviewCard.ChaoxingAssignments -> R.string.feature_chaoxing_assignments
    OverviewCard.Exam -> R.string.feature_exam_schedule
    OverviewCard.Announcement -> R.string.announcement_title
}
