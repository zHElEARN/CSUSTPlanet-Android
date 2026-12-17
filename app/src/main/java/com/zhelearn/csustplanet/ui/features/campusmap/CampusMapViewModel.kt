package com.zhelearn.csustplanet.ui.features.campusmap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustkit.Campus
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.campusmap.CampusBuilding
import com.zhelearn.csustplanet.data.campusmap.CampusMapProjection
import com.zhelearn.csustplanet.data.campusmap.CampusMapRepository
import com.zhelearn.csustplanet.data.campusmap.MapTileLayer
import com.zhelearn.csustplanet.data.campusmap.NormalizedPoint
import com.zhelearn.csustplanet.data.campusmap.mapCenter
import com.zhelearn.csustplanet.ui.components.ErrorMessage
import com.zhelearn.csustplanet.ui.components.toErrorMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class CampusMapCameraTarget(
    val id: Long,
    val center: NormalizedPoint,
    val scale: Double,
    val animate: Boolean,
)

internal data class CampusMapUiState(
    val selectedCampus: Campus? = null,
    val tileLayer: MapTileLayer? = null,
    val allBuildings: List<CampusBuilding> = emptyList(),
    val selectedCategory: String? = null,
    val searchQuery: String = "",
    val selectedBuildingId: String? = null,
    val isBuildingsListShown: Boolean = true,
    val isLoading: Boolean = false,
    val error: ErrorMessage? = null,
    val cameraTarget: CampusMapCameraTarget? = null,
) {
    val campusBuildings: List<CampusBuilding>
        get() = selectedCampus?.let { campus ->
            val campusName = campus.shortName()
            allBuildings.filter { it.campus == campusName }
        } ?: allBuildings

    val availableCategories: List<String?>
        get() = buildList {
            add(null)
            val seen = HashSet<String>()
            for (building in campusBuildings) {
                if (seen.add(building.category)) {
                    add(building.category)
                }
            }
        }

    val filteredBuildings: List<CampusBuilding>
        get() {
            val byCategory = selectedCategory?.let { category ->
                campusBuildings.filter { it.category == category }
            } ?: campusBuildings
            if (searchQuery.isBlank()) return byCategory
            return byCategory.filter { fuzzyMatches(it.name, searchQuery) }
        }
}

internal class CampusMapViewModel(
    private val repository: CampusMapRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(CampusMapUiState())
    val state: StateFlow<CampusMapUiState> = mutableState.asStateFlow()

    private var cameraRequestId = 0L

    init {
        viewModelScope.launch {
            val (savedCampus, savedLayer) = repository.readPreferences()
            mutableState.update {
                it.copy(
                    selectedCampus = savedCampus,
                    tileLayer = savedLayer,
                    cameraTarget = campusCameraTarget(savedCampus, animate = false),
                )
            }
            loadBuildings()
        }
    }

    fun selectCampus(campus: Campus?) {
        if (mutableState.value.selectedCampus == campus) {
            mutableState.update { it.copy(cameraTarget = campusCameraTarget(campus, animate = true)) }
            return
        }
        mutableState.update {
            it.copy(
                selectedCampus = campus,
                selectedCategory = null,
                selectedBuildingId = null,
                cameraTarget = campusCameraTarget(campus, animate = true),
            )
        }
        viewModelScope.launch {
            repository.setSelectedCampus(campus)
        }
    }

    fun selectTileLayer(layer: MapTileLayer) {
        if (mutableState.value.tileLayer == layer) return
        mutableState.update { it.copy(tileLayer = layer) }
        viewModelScope.launch {
            repository.setTileLayer(layer)
        }
    }

    fun selectCategory(category: String?) {
        mutableState.update { it.copy(selectedCategory = category) }
    }

    fun updateSearchQuery(query: String) {
        mutableState.update { it.copy(searchQuery = query) }
    }

    fun selectBuilding(buildingId: String) {
        val building = mutableState.value.allBuildings.firstOrNull { it.id == buildingId } ?: return
        mutableState.update { current ->
            if (current.selectedBuildingId == building.id) {
                current.copy(selectedBuildingId = null)
            } else {
                current.copy(
                    selectedBuildingId = building.id,
                    cameraTarget = buildingCameraTarget(building),
                )
            }
        }
    }

    fun clearSelectedBuilding() {
        if (mutableState.value.selectedBuildingId != null) {
            mutableState.update { it.copy(selectedBuildingId = null) }
        }
    }

    fun toggleBuildingsList() {
        mutableState.update { it.copy(isBuildingsListShown = !it.isBuildingsListShown) }
    }

    fun clearError() {
        mutableState.update { it.copy(error = null) }
    }

    private suspend fun loadBuildings() {
        val cached = repository.readCachedBuildings()
        if (cached.isNotEmpty()) {
            mutableState.update { it.copy(allBuildings = cached) }
        }

        mutableState.update { it.copy(isLoading = true) }
        try {
            val fresh = repository.fetchBuildings()
            mutableState.update { it.copy(allBuildings = fresh, isLoading = false) }
        } catch (error: Exception) {
            mutableState.update { current ->
                current.copy(
                    isLoading = false,
                    error = if (current.allBuildings.isEmpty()) {
                        error.toErrorMessage(R.string.campus_map_load_error)
                    } else {
                        null
                    },
                )
            }
        }
    }

    private fun campusCameraTarget(campus: Campus?, animate: Boolean): CampusMapCameraTarget {
        val center = campus?.mapCenter ?: CampusMapProjection.allCampusesCenter
        val scale = when (campus) {
            Campus.JINPENLING -> JINPENLING_SCALE
            Campus.YUNTANG -> YUNTANG_SCALE
            null -> ALL_CAMPUSES_SCALE
        }
        return CampusMapCameraTarget(
            id = ++cameraRequestId,
            center = center,
            scale = scale,
            animate = animate,
        )
    }

    private fun buildingCameraTarget(building: CampusBuilding): CampusMapCameraTarget =
        CampusMapCameraTarget(
            id = ++cameraRequestId,
            center = building.center,
            scale = BUILDING_FOCUS_SCALE,
            animate = true,
        )
}

private val chineseNumberReplacements = listOf(
    "十一" to "11",
    "十二" to "12",
    "十三" to "13",
    "十四" to "14",
    "十五" to "15",
    "十六" to "16",
    "十" to "10",
    "一" to "1",
    "二" to "2",
    "三" to "3",
    "四" to "4",
    "五" to "5",
    "六" to "6",
    "七" to "7",
    "八" to "8",
    "九" to "9",
)

private fun normalizeNumbers(input: String): String {
    var result = input
    for ((chinese, arabic) in chineseNumberReplacements) {
        result = result.replace(chinese, arabic)
    }
    return result
}

private fun fuzzyMatches(source: String, query: String): Boolean {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return true
    val target = normalizeNumbers(source.lowercase())
    val pattern = normalizeNumbers(trimmed.lowercase())
    var targetIndex = 0
    var patternIndex = 0
    while (patternIndex < pattern.length && targetIndex < target.length) {
        if (pattern[patternIndex] == target[targetIndex]) {
            patternIndex++
        }
        targetIndex++
    }
    return patternIndex == pattern.length
}
