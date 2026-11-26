package com.zhelearn.csustplanet.ui.features.electricity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustkit.*
import com.zhelearn.csustplanet.data.electricity.*
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

internal data class ElectricityState(
    val dorms: List<Dorm> = emptyList(), val records: List<Reading> = emptyList(), val loading: Boolean = true,
    val querying: Set<Long> = emptySet(), val error: String? = null,
    val campus: Campus = Campus.JINPENLING, val buildings: List<Building> = emptyList(), val building: Building? = null,
    val rooms: List<com.zhelearn.csustkit.Room> = emptyList(), val room: com.zhelearn.csustkit.Room? = null,
    val loadingBuildings: Boolean = false, val loadingRooms: Boolean = false,
)
internal class ElectricityViewModel(private val repo: ElectricityRepository) : ViewModel() {
    private val mutable = MutableStateFlow(ElectricityState())
    val state = mutable.asStateFlow()
    private var buildingJob: Job? = null
    private var roomJob: Job? = null
    private var buildingsCacheJob: Job? = null
    private var roomsCacheJob: Job? = null
    private var buildingsGeneration = 0
    private var roomsGeneration = 0
    init {
        val since = ZonedDateTime.now().minusMonths(3).toInstant().toEpochMilli()
        viewModelScope.launch {
            combine(repo.dao.observeDorms(), repo.dao.observeRecent(since)) { dorms, readings -> dorms to readings }
                .catch { e -> mutable.update { it.copy(loading = false, error = e.message ?: "读取宿舍数据失败") } }
                .collect { (dorms, records) ->
                    val cutoff = ZonedDateTime.now().minusMonths(3).toInstant().toEpochMilli()
                    mutable.update { it.copy(dorms = dorms, records = records.filter { record -> record.time >= cutoff }, loading = false) }
                }
        }
    }
    private fun action(block: suspend () -> Unit) = viewModelScope.launch {
        try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) {
            mutable.update { it.copy(error = e.message ?: "操作失败，请重试") }
        }
    }
    fun clearError() { mutable.update { it.copy(error = null) } }
    fun openAdd() { selectCampus(Campus.JINPENLING) }
    fun selectCampus(campus: Campus) {
        val generation = ++buildingsGeneration
        roomsGeneration++
        buildingJob?.cancel(); roomJob?.cancel(); buildingsCacheJob?.cancel(); roomsCacheJob?.cancel()
        mutable.update { it.copy(campus = campus, buildings = emptyList(), building = null, rooms = emptyList(), room = null, loadingBuildings = true, loadingRooms = false) }
        buildingsCacheJob = viewModelScope.launch {
            repo.observeBuildings(campus).collect { cached ->
                if (generation != buildingsGeneration) return@collect
                val list = cached?.value.orEmpty().sortedBy { it.name }
                val current = mutable.value
                if (current.campus != campus) return@collect
                val previousBuilding = current.building
                val selectedBuilding = previousBuilding?.let { old -> list.firstOrNull { it.id == old.id } }
                val buildingChanged = previousBuilding != selectedBuilding
                if (buildingChanged) {
                    roomsGeneration++
                    roomJob?.cancel(); roomsCacheJob?.cancel()
                }
                mutable.update { state ->
                    if (state.campus != campus || generation != buildingsGeneration) state
                    else {
                        state.copy(
                            buildings = list,
                            building = selectedBuilding,
                            rooms = if (buildingChanged) emptyList() else state.rooms,
                            room = if (buildingChanged) null else state.room,
                            loadingRooms = if (buildingChanged) false else state.loadingRooms,
                        )
                    }
                }
                if (buildingChanged && selectedBuilding != null) selectBuilding(selectedBuilding)
            }
        }
        buildingJob = action {
            try { repo.buildings(campus, useCache = false) }
            finally { if (generation == buildingsGeneration) mutable.update { if (it.campus == campus) it.copy(loadingBuildings = false) else it } }
        }
    }
    fun selectBuilding(building: Building) {
        val generation = ++roomsGeneration
        roomJob?.cancel(); roomsCacheJob?.cancel()
        mutable.update { it.copy(building = building, rooms = emptyList(), room = null, loadingRooms = true) }
        roomsCacheJob = viewModelScope.launch {
            repo.observeRooms(building).collect { cached ->
                if (generation != roomsGeneration) return@collect
                val list = cached?.value.orEmpty().sortedBy { it.name }
                val current = mutable.value
                if (current.building?.id != building.id || current.campus != building.campus) return@collect
                val selectedRoom = current.room?.let { old -> list.firstOrNull { it.id == old.id } }
                mutable.update { state ->
                    if (state.building?.id != building.id || state.campus != building.campus || generation != roomsGeneration) state
                    else state.copy(rooms = list, room = selectedRoom)
                }
            }
        }
        roomJob = action {
            try { repo.rooms(building, useCache = false) }
            finally { if (generation == roomsGeneration) mutable.update { if (it.building?.id == building.id) it.copy(loadingRooms = false) else it } }
        }
    }
    fun selectRoom(room: com.zhelearn.csustkit.Room) { mutable.update { it.copy(room = room) } }
    fun addDorm() = action {
        val room = state.value.room ?: return@action
        if (repo.dao.insertDorm(Dorm(campus = room.building.campus.name, building = room.building.name, room = room.name)) == -1L)
            mutable.update { it.copy(error = "该宿舍信息已存在") }
    }
    fun query(dorm: Dorm) {
        if (dorm.id in state.value.querying) return
        mutable.update { it.copy(querying = it.querying + dorm.id) }
        action { try { repo.query(dorm) } finally { mutable.update { it.copy(querying = it.querying - dorm.id) } } }
    }
    fun toggleFavorite(id: Long) = action { repo.dao.toggleFavorite(id) }
    fun deleteDorm(id: Long) = action { repo.dao.deleteDorm(id) }
    fun deleteRecord(dormId: Long, id: Long) = action { repo.dao.removeReading(dormId, id) }
    fun clearHistory(id: Long) = action { repo.dao.clearHistory(id) }
}
internal fun readingsFor(dormId: Long, state: ElectricityState) = state.records.filter { it.dormId == dormId }
internal fun prediction(readings: List<Reading>): Instant? = predictExhaustionDate(readings.map { ElectricityRecord(Instant.ofEpochMilli(it.time), it.electricity) })?.takeIf { it.isAfter(Instant.now()) }
internal fun campusName(name: String): String = Campus.valueOf(name).displayName()
