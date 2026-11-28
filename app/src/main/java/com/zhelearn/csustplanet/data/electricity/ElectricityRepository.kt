package com.zhelearn.csustplanet.data.electricity

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room.Room
import com.zhelearn.csustkit.Building
import com.zhelearn.csustkit.Campus
import com.zhelearn.csustkit.CampusCardHelperInterface
import com.zhelearn.csustkit.Room as CampusRoom
import com.zhelearn.csustplanet.data.auth.AuthRepository
import com.zhelearn.csustplanet.data.cache.Cached
import com.zhelearn.csustplanet.data.cache.cacheKey
import com.zhelearn.csustplanet.data.cache.observeCached
import com.zhelearn.csustplanet.data.cache.writeCached
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

@Serializable private data class CachedBuilding(val name: String, val id: String, val campus: String)
@Serializable private data class CachedRoom(val name: String, val id: String, val building: CachedBuilding)
internal class ElectricityLookupException(message: String) : Exception(message)
internal class ElectricityRepository(
    context: Context,
    private val auth: AuthRepository,
    helper: Lazy<CampusCardHelperInterface>,
    private val onReadingSaved: suspend (Long) -> Unit,
) {
    private val helper by helper
    val dao = Room.databaseBuilder(context, ElectricityDatabase::class.java, "electricity.db").build().electricityDao()
    private val cache = PreferenceDataStoreFactory.create(corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { File(context.noBackupFilesDir, "electricity_cache.preferences_pb") })
    private fun key(prefix: String, name: String) = cacheKey("$prefix:$name")
    private fun Building.cached() = CachedBuilding(name, id, campus.name)
    private fun CachedBuilding.restoreOrNull() = Campus.entries.firstOrNull { it.name == campus }?.let { Building(name, id, it) }
    private fun buildingCacheKey(campus: Campus) = key("buildings", campus.name)
    private fun roomCacheKey(building: Building) = key("rooms", "${building.campus.name}:${building.id}")
    fun observeBuildings(campus: Campus): Flow<Cached<List<Building>>?> =
        cache.observeCached<List<CachedBuilding>>(buildingCacheKey(campus)).map { cached ->
            val restored = cached?.value?.map { it.restoreOrNull() }
            if (cached == null || restored == null || restored.any { it == null || it.campus != campus }) null
            else Cached(restored.filterNotNull(), cached.cachedAt)
        }
    fun observeRooms(building: Building): Flow<Cached<List<CampusRoom>>?> =
        cache.observeCached<List<CachedRoom>>(roomCacheKey(building)).map { cached ->
            val restored = cached?.value?.map { room ->
                room.building.restoreOrNull()?.takeIf { it.campus == building.campus && it.id == building.id }
                    ?.let { CampusRoom(room.name, room.id, building) }
            }
            if (cached == null || restored == null || restored.any { it == null }) null
            else Cached(restored.filterNotNull(), cached.cachedAt)
        }
    suspend fun buildings(campus: Campus, useCache: Boolean = true): List<Building> {
        val key = buildingCacheKey(campus)
        if (useCache) observeBuildings(campus).first()?.value?.let { return it }
        val result = auth.withCampusCardSession { helper.getBuildings(campus) }
        cache.writeCached(key, result.map { b -> b.cached() })
        return result
    }
    suspend fun rooms(building: Building, useCache: Boolean = true): List<CampusRoom> {
        val key = roomCacheKey(building)
        if (useCache) observeRooms(building).first()?.value?.let { return it }
        val result = auth.withCampusCardSession { helper.getRooms(building) }
        cache.writeCached(key, result.map { room -> CachedRoom(room.name, room.id, room.building.cached()) })
        return result
    }
    suspend fun query(dorm: Dorm) {
        val campus = Campus.entries.firstOrNull { it.name == dorm.campus } ?: throw ElectricityLookupException("未找到校区")
        val building = buildings(campus).firstOrNull { it.name == dorm.building } ?: throw ElectricityLookupException("未找到楼栋")
        val room = rooms(building).firstOrNull { it.name == dorm.room } ?: throw ElectricityLookupException("未找到宿舍")
        val amount = auth.withCampusCardSession { helper.getElectricity(room) }
        dao.saveReading(dorm.id, amount, System.currentTimeMillis())
        onReadingSaved(dorm.id)
    }
}
