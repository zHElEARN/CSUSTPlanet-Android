package com.zhelearn.csustplanet.ui.features.campusmap

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import com.zhelearn.csustkit.Campus
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.campusmap.CampusBuilding
import com.zhelearn.csustplanet.data.campusmap.CampusMapProjection
import com.zhelearn.csustplanet.data.campusmap.MapTileLayer
import com.zhelearn.csustplanet.data.campusmap.NormalizedPoint
import com.zhelearn.csustplanet.ui.components.PageTopAppBar
import com.zhelearn.csustplanet.ui.components.SearchField
import com.zhelearn.csustplanet.ui.components.SnackbarMessage
import kotlinx.coroutines.launch
import ovh.plrapps.mapcompose.api.addMarker
import ovh.plrapps.mapcompose.api.addPath
import ovh.plrapps.mapcompose.api.centroidX
import ovh.plrapps.mapcompose.api.centroidY
import ovh.plrapps.mapcompose.api.makePathDataBuilder
import ovh.plrapps.mapcompose.api.onMarkerClick
import ovh.plrapps.mapcompose.api.onPathClick
import ovh.plrapps.mapcompose.api.onTap
import ovh.plrapps.mapcompose.api.removeAllMarkers
import ovh.plrapps.mapcompose.api.removeAllPaths
import ovh.plrapps.mapcompose.api.scale
import ovh.plrapps.mapcompose.api.scrollTo
import ovh.plrapps.mapcompose.api.setStateChangeListener
import ovh.plrapps.mapcompose.api.snapScrollTo
import ovh.plrapps.mapcompose.api.updateMarkerZ
import ovh.plrapps.mapcompose.api.updatePath
import ovh.plrapps.mapcompose.ui.MapUI
import ovh.plrapps.mapcompose.ui.layout.Forced
import ovh.plrapps.mapcompose.ui.state.MapState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CampusMapScreen(
    state: CampusMapUiState,
    onBack: () -> Unit,
    onSelectCampus: (Campus?) -> Unit,
    onSelectTileLayer: (MapTileLayer) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectBuilding: (String) -> Unit,
    onClearSelectedBuilding: () -> Unit,
    onToggleBuildingsList: () -> Unit,
    onOpenOnlineMap: () -> Unit,
    onClearError: () -> Unit,
) {
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val tileClient = remember(context) { CampusMapTileClient.get(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    SnackbarMessage(snackbarHostState, state.error, onClearError)

    val filteredBuildings = state.filteredBuildings
    val strokePrimaryColor = MaterialTheme.colorScheme.onSurface
    val currentOnSelectBuilding by rememberUpdatedState(onSelectBuilding)
    val currentOnClearSelectedBuilding by rememberUpdatedState(onClearSelectedBuilding)
    val filteredBuildingsState = rememberUpdatedState(filteredBuildings)
    val selectedBuildingIdState = rememberUpdatedState(state.selectedBuildingId)
    val darkLabelStyleState = rememberUpdatedState(isDark || state.tileLayer == MapTileLayer.AmapSatellite)
    val density = LocalDensity.current

    val savedViewport = rememberSaveable {
        doubleArrayOf(
            CampusMapProjection.allCampusesCenter.x,
            CampusMapProjection.allCampusesCenter.y,
            ALL_CAMPUSES_SCALE,
        )
    }
    var handledCameraTargetId by rememberSaveable { mutableLongStateOf(0L) }

    val mapState = remember(tileClient) {
        MapState(
            levelCount = MAP_LEVEL_COUNT,
            fullWidth = MAP_FULL_SIZE,
            fullHeight = MAP_FULL_SIZE,
            tileSize = MAP_TILE_SIZE,
            workerCount = 16,
        ) {
            magnifyingFactor(1)
            minimumScaleMode(Forced(MAP_MIN_SCALE))
            maxScale(MAP_MAX_SCALE)
            scale(savedViewport[2])
            scroll(savedViewport[0], savedViewport[1])
            preloadingPadding(MAP_TILE_SIZE)
        }.apply {
            setStateChangeListener {
                if (centroidX > 0.0 && centroidY > 0.0) {
                    savedViewport[0] = centroidX
                    savedViewport[1] = centroidY
                    savedViewport[2] = scale
                }
            }
            onPathClick { id, _, _ -> currentOnSelectBuilding(id) }
            onMarkerClick { id, _, _ -> currentOnSelectBuilding(id) }
            onTap { x, y ->
                val hit = filteredBuildingsState.value.firstOrNull { it.polygon.containsPoint(x, y) }
                if (hit != null) {
                    currentOnSelectBuilding(hit.id)
                } else {
                    currentOnClearSelectedBuilding()
                }
            }
        }
    }

    DisposableEffect(mapState) {
        onDispose {
            mapState.shutdown()
        }
    }

    // Apply tile source and theme filter whenever layer or dark mode changes.
    LaunchedEffect(mapState, state.tileLayer, isDark) {
        val layer = state.tileLayer ?: return@LaunchedEffect
        applyMapTileLayer(mapState, tileClient, layer, isDark)
    }

    // Sync building polygons & centroid labels whenever filtered buildings change.
    val visibleLabelIdsState = remember(mapState, filteredBuildings, density) {
        derivedStateOf {
            val selectedId = selectedBuildingIdState.value
            val currentScale = mapState.scale
            if (currentScale < BUILDING_LABEL_MIN_SCALE) {
                return@derivedStateOf setOfNotNull(selectedId)
            }
            if (currentScale >= 1.35) {
                return@derivedStateOf filteredBuildings.mapTo(HashSet(filteredBuildings.size)) { it.id }
            }
            // Quantize scale slightly so culling stays stable during smooth gestures.
            val bucketScale = ((currentScale * 5.0).toInt().coerceAtLeast(1)) / 5.0
            val minDxPx = with(density) { 54.dp.toPx() }
            val minDyPx = with(density) { 16.dp.toPx() }
            val worldPx = MAP_FULL_SIZE * bucketScale

            val accepted = ArrayList<CampusBuilding>(filteredBuildings.size)
            val result = HashSet<String>()
            // Always prioritize the selected building so its label is never culled.
            val ordered = if (selectedId != null) {
                filteredBuildings.sortedByDescending { it.id == selectedId }
            } else {
                filteredBuildings
            }
            for (building in ordered) {
                val isSelected = building.id == selectedId
                val collides = !isSelected && accepted.any { shown ->
                    abs(building.center.x - shown.center.x) * worldPx < minDxPx &&
                        abs(building.center.y - shown.center.y) * worldPx < minDyPx
                }
                if (!collides) {
                    accepted.add(building)
                    result.add(building.id)
                }
            }
            result
        }
    }

    LaunchedEffect(mapState, filteredBuildings) {
        mapState.removeAllPaths()
        mapState.removeAllMarkers()

        val selectedId = selectedBuildingIdState.value
        for (building in filteredBuildings) {
            val isSelected = selectedId == building.id
            if (building.polygon.size >= 3) {
                val pathData = mapState.makePathDataBuilder().apply {
                    for (point in building.polygon) {
                        addPoint(point.x, point.y)
                    }
                }.build()
                if (pathData != null) {
                    val baseColor = buildingCategoryColor(building.category)
                    mapState.addPath(
                        id = building.id,
                        pathData = pathData,
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) strokePrimaryColor else baseColor,
                        fillColor = baseColor.copy(alpha = if (isSelected) 0.72f else 0.42f),
                        simplify = 0f,
                        clickable = true,
                        zIndex = if (isSelected) 2f else 1f,
                    )
                }
            }
            mapState.addMarker(
                id = building.id,
                x = building.center.x,
                y = building.center.y,
                relativeOffset = Offset(-0.5f, -0.5f),
                zIndex = if (isSelected) 2f else 1f,
                clickable = true,
            ) {
                val selected = selectedBuildingIdState.value == building.id
                if (selected || building.id in visibleLabelIdsState.value) {
                    BuildingMapLabel(
                        name = building.name,
                        accentColor = buildingCategoryColor(building.category),
                        selected = selected,
                        onDarkMap = darkLabelStyleState.value,
                    )
                }
            }
        }
    }

    // Update polygon & marker highlight styling when selection or theme changes without recreating overlays.
    LaunchedEffect(mapState, state.selectedBuildingId, strokePrimaryColor) {
        for (building in filteredBuildingsState.value) {
            val isSelected = building.id == state.selectedBuildingId
            val zIndex = if (isSelected) 2f else 1f
            mapState.updateMarkerZ(building.id, zIndex)
            if (building.polygon.size < 3) continue
            val baseColor = buildingCategoryColor(building.category)
            mapState.updatePath(
                id = building.id,
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) strokePrimaryColor else baseColor,
                fillColor = baseColor.copy(alpha = if (isSelected) 0.72f else 0.42f),
                zIndex = zIndex,
            )
        }
    }

    var campusMenuExpanded by remember { mutableStateOf(false) }
    var moreMenuExpanded by remember { mutableStateOf(false) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 720.dp
        val viewportHeight = maxHeight

        // Drive map camera on campus change or building selection.
        val screenOffset = if (!isWide && state.isBuildingsListShown) {
            Offset(-0.5f, -0.33f)
        } else {
            Offset(-0.5f, -0.5f)
        }
        LaunchedEffect(mapState, state.cameraTarget?.id) {
            val target = state.cameraTarget ?: return@LaunchedEffect
            if (target.id == handledCameraTargetId) return@LaunchedEffect
            handledCameraTargetId = target.id
            if (target.animate) {
                mapState.scrollTo(
                    x = target.center.x,
                    y = target.center.y,
                    destScale = target.scale,
                    screenOffset = screenOffset,
                )
            } else {
                mapState.scale = target.scale
                mapState.snapScrollTo(
                    x = target.center.x,
                    y = target.center.y,
                    screenOffset = screenOffset,
                )
            }
        }

        val topBar: @Composable () -> Unit = {
            PageTopAppBar(
                title = stringResource(R.string.feature_campus_map),
                subtitle = state.selectedCampus?.displayName(),
                onBack = onBack,
                actions = {
                    // Campus selector
                    Box {
                        IconButton(onClick = { campusMenuExpanded = true }) {
                            Icon(
                                Icons.Outlined.Apartment,
                                contentDescription = stringResource(R.string.campus_map_select_campus),
                            )
                        }
                        DropdownMenu(
                            expanded = campusMenuExpanded,
                            onDismissRequest = { campusMenuExpanded = false },
                        ) {
                            listOf(null, Campus.JINPENLING, Campus.YUNTANG).forEach { campus ->
                                CampusMenuItem(
                                    label = campus?.displayName()
                                        ?: stringResource(R.string.campus_map_all_campuses),
                                    selected = state.selectedCampus == campus,
                                    onClick = {
                                        campusMenuExpanded = false
                                        onSelectCampus(campus)
                                    },
                                )
                            }
                        }
                    }

                    // Toggle buildings list panel
                    IconButton(onClick = onToggleBuildingsList) {
                        Icon(
                            Icons.AutoMirrored.Outlined.FormatListBulleted,
                            contentDescription = stringResource(R.string.campus_map_toggle_list),
                            tint = if (state.isBuildingsListShown) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }

                    // More actions (tile layer switcher + online campus map)
                    Box {
                        IconButton(onClick = { moreMenuExpanded = true }) {
                            Icon(
                                Icons.Outlined.MoreVert,
                                contentDescription = stringResource(R.string.campus_map_more_actions),
                            )
                        }
                        DropdownMenu(
                            expanded = moreMenuExpanded,
                            onDismissRequest = { moreMenuExpanded = false },
                        ) {
                            Text(
                                text = stringResource(R.string.campus_map_switch_layer),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                            listOf(
                                MapTileLayer.AmapStandard to R.string.campus_map_layer_amap_standard,
                                MapTileLayer.AmapSatellite to R.string.campus_map_layer_amap_satellite,
                                MapTileLayer.Tencent to R.string.campus_map_layer_tencent,
                            ).forEach { (layer, labelRes) ->
                                CampusMenuItem(
                                    label = stringResource(labelRes),
                                    selected = state.tileLayer == layer,
                                    onClick = {
                                        moreMenuExpanded = false
                                        onSelectTileLayer(layer)
                                    },
                                )
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.campus_map_online_map)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Public, contentDescription = null)
                                },
                                onClick = {
                                    moreMenuExpanded = false
                                    onOpenOnlineMap()
                                },
                            )
                        }
                    }
                },
            )
        }

        if (isWide) {
            Scaffold(
                topBar = topBar,
                snackbarHost = { SnackbarHost(snackbarHostState) },
            ) { padding ->
                Row(
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .consumeWindowInsets(padding),
                ) {
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        CampusMapCanvas(
                            mapState = mapState,
                            isLoading = state.isLoading && state.allBuildings.isEmpty(),
                        )
                    }
                    AnimatedVisibility(
                        visible = state.isBuildingsListShown,
                        enter = expandHorizontally(expandFrom = Alignment.End),
                        exit = shrinkHorizontally(shrinkTowards = Alignment.End),
                    ) {
                        Row(Modifier.fillMaxHeight()) {
                            VerticalDivider()
                            Surface(
                                modifier = Modifier
                                    .width(360.dp)
                                    .fillMaxHeight()
                                    .imePadding(),
                                color = MaterialTheme.colorScheme.surface,
                            ) {
                                BuildingsListPanel(
                                    state = state,
                                    onSearchQueryChange = onSearchQueryChange,
                                    onSelectCategory = onSelectCategory,
                                    onSelectBuilding = onSelectBuilding,
                                    onSearchFocused = {},
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val coroutineScope = rememberCoroutineScope()
            val focusManager = LocalFocusManager.current
            val sheetState = rememberBottomSheetState(
                initialValue = if (state.isBuildingsListShown) SheetValue.PartiallyExpanded else SheetValue.Hidden,
            )
            val scaffoldState = rememberBottomSheetScaffoldState(
                bottomSheetState = sheetState,
                snackbarHostState = snackbarHostState,
            )

            // Sync ViewModel toggle -> bottom sheet visibility.
            LaunchedEffect(state.isBuildingsListShown) {
                if (state.isBuildingsListShown) {
                    if (sheetState.currentValue == SheetValue.Hidden || sheetState.targetValue == SheetValue.Hidden) {
                        sheetState.partialExpand()
                    }
                } else {
                    focusManager.clearFocus()
                    if (sheetState.currentValue != SheetValue.Hidden || sheetState.targetValue != SheetValue.Hidden) {
                        sheetState.hide()
                    }
                }
            }

            // Sync user swipe-to-hide -> ViewModel toggle state.
            LaunchedEffect(sheetState.currentValue) {
                if (sheetState.currentValue == SheetValue.Hidden && state.isBuildingsListShown) {
                    onToggleBuildingsList()
                }
            }

            val peekHeight = (viewportHeight * 0.34f).coerceIn(220.dp, 310.dp)
            val maxSheetHeight = (viewportHeight * 0.72f).coerceAtLeast(peekHeight)

            BottomSheetScaffold(
                scaffoldState = scaffoldState,
                topBar = topBar,
                sheetPeekHeight = peekHeight,
                sheetContainerColor = MaterialTheme.colorScheme.surface,
                sheetContent = {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = maxSheetHeight)
                            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
                    ) {
                        BuildingsListPanel(
                            state = state,
                            onSearchQueryChange = onSearchQueryChange,
                            onSelectCategory = onSelectCategory,
                            onSelectBuilding = { buildingId ->
                                onSelectBuilding(buildingId)
                                if (sheetState.currentValue == SheetValue.Expanded) {
                                    coroutineScope.launch { sheetState.partialExpand() }
                                }
                            },
                            onSearchFocused = {
                                coroutineScope.launch { sheetState.expand() }
                            },
                        )
                    }
                },
            ) { _ ->
                // Render map edge-to-edge under the sheet so dragging reveals tiles seamlessly
                // and camera screenOffset centers targets in the visible area above the sheet.
                Box(Modifier.fillMaxSize()) {
                    CampusMapCanvas(
                        mapState = mapState,
                        isLoading = state.isLoading && state.allBuildings.isEmpty(),
                    )
                }
            }
        }
    }
}

@Composable
private fun CampusMapCanvas(
    mapState: MapState,
    isLoading: Boolean,
) {
    Box(Modifier.fillMaxSize()) {
        MapUI(
            modifier = Modifier.fillMaxSize(),
            state = mapState,
        )

        if (isLoading) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp),
                shape = RoundedCornerShape(999.dp),
                tonalElevation = 3.dp,
                shadowElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = stringResource(R.string.campus_map_loading),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun BuildingMapLabel(
    name: String,
    accentColor: Color,
    selected: Boolean,
    onDarkMap: Boolean,
) {
    if (selected) {
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = accentColor,
            border = BorderStroke(1.dp, Color.White),
            shadowElevation = 3.dp,
        ) {
            Text(
                text = name,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                color = Color.White,
                style = TextStyle(
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        val density = LocalDensity.current
        val strokeWidthPx = remember(density) { with(density) { 2.5.dp.toPx() } }
        val textColor = if (onDarkMap) Color(0xFFF0F2F7) else Color(0xFF1F2229)
        val haloColor = if (onDarkMap) Color(0xE614171D) else Color(0xEBFFFFFF)
        val baseStyle = TextStyle(
            fontSize = 9.5.sp,
            lineHeight = 11.sp,
            fontWeight = FontWeight.Medium,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = name,
                color = haloColor,
                style = baseStyle.copy(
                    drawStyle = Stroke(width = strokeWidthPx, join = StrokeJoin.Round),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = name,
                color = textColor,
                style = baseStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BuildingsListPanel(
    state: CampusMapUiState,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onSelectBuilding: (String) -> Unit,
    onSearchFocused: () -> Unit,
) {
    val filteredBuildings = state.filteredBuildings
    val filteredBuildingsState = rememberUpdatedState(filteredBuildings)
    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current

    // Auto-scroll to selected building when selection changes (e.g. tapped on the map).
    LaunchedEffect(state.selectedBuildingId) {
        val selectedId = state.selectedBuildingId ?: return@LaunchedEffect
        val index = filteredBuildingsState.value.indexOfFirst { it.id == selectedId }
        if (index >= 0) {
            listState.animateScrollToItem(index)
        }
    }

    Column(Modifier.fillMaxSize()) {
        SearchField(
            query = state.searchQuery,
            onQueryChange = onSearchQueryChange,
            placeholder = stringResource(R.string.campus_map_search_placeholder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) onSearchFocused()
                },
        )

        Spacer(Modifier.height(8.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(state.availableCategories, key = { it ?: "__all__" }) { category ->
                FilterChip(
                    selected = state.selectedCategory == category,
                    onClick = { onSelectCategory(category) },
                    label = {
                        Text(category ?: stringResource(R.string.campus_map_category_all))
                    },
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        if (filteredBuildings.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.isLoading && state.searchQuery.isBlank()) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 2.5.dp,
                        )
                    } else {
                        Icon(
                            Icons.Outlined.SearchOff,
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = if (state.searchQuery.isNotBlank()) {
                            stringResource(R.string.campus_map_no_search_results, state.searchQuery)
                        } else if (state.isLoading) {
                            stringResource(R.string.campus_map_loading)
                        } else {
                            stringResource(R.string.campus_map_empty_buildings)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filteredBuildings, key = { it.id }) { building ->
                    BuildingCard(
                        building = building,
                        selected = building.id == state.selectedBuildingId,
                        onClick = {
                            focusManager.clearFocus()
                            onSelectBuilding(building.id)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun BuildingCard(
    building: CampusBuilding,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val categoryColor = buildingCategoryColor(building.category)
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (selected) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape)
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick),
        shape = shape,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(categoryColor.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = buildingCategoryIcon(building.category),
                    contentDescription = null,
                    tint = categoryColor,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = building.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.campus_map_building_subtitle,
                        building.campus,
                        building.category,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CampusMenuItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(label) },
        trailingIcon = if (selected) {
            {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        } else {
            null
        },
        onClick = onClick,
    )
}

private fun List<NormalizedPoint>.containsPoint(x: Double, y: Double): Boolean {
    if (size < 3) return false
    var inside = false
    var j = lastIndex
    for (i in indices) {
        val pi = this[i]
        val pj = this[j]
        if ((pi.y > y) != (pj.y > y) &&
            x < (pj.x - pi.x) * (y - pi.y) / (pj.y - pi.y) + pi.x
        ) {
            inside = !inside
        }
        j = i
    }
    return inside
}
