package com.zhelearn.csustplanet.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.zhelearn.csustplanet.AppTab
import com.zhelearn.csustplanet.MainTabRoute
import com.zhelearn.csustplanet.ui.features.featureGroups

private val mainTabs = AppTab.entries.filter { it != AppTab.Features }
private val drawerRoutes: List<NavKey?> = mainTabs.map(::MainTabRoute) + featureGroups.flatMap { group ->
    listOf(null) + group.entries.mapNotNull { it.route }
}

@Composable
internal fun AppNavigationDrawer(
    selectedRoot: NavKey,
    unreadAnnouncements: Int,
    onSelect: (NavKey) -> Unit,
    listState: LazyListState,
) {
    LaunchedEffect(selectedRoot) {
        val index = drawerRoutes.indexOf(selectedRoot)
        if (index >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == index }) {
            listState.scrollToItem(index)
        }
    }
    PermanentDrawerSheet(Modifier.width(240.dp).fillMaxHeight()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
        ) {
            items(mainTabs, key = { it.titleRes }) { tab ->
                val route = MainTabRoute(tab)
                NavigationDrawerItem(
                    label = { Text(stringResource(tab.titleRes)) },
                    icon = { Icon(tab.icon, contentDescription = null) },
                    badge = if (tab == AppTab.Overview && unreadAnnouncements > 0) {
                        { Badge { Text(unreadAnnouncements.toString()) } }
                    } else null,
                    selected = route == selectedRoot,
                    onClick = { onSelect(route) },
                )
            }
            featureGroups.forEach { group ->
                item(key = group.titleRes) {
                    Text(
                        text = stringResource(group.titleRes),
                        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp)
                            .semantics { heading() },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                items(group.entries.filter { it.route != null }, key = { it.titleRes }) { entry ->
                    val route = entry.route ?: return@items
                    NavigationDrawerItem(
                        label = { Text(stringResource(entry.titleRes)) },
                        icon = { Icon(entry.icon, contentDescription = null) },
                        selected = route == selectedRoot,
                        onClick = { onSelect(route) },
                    )
                }
            }
        }
    }
}
