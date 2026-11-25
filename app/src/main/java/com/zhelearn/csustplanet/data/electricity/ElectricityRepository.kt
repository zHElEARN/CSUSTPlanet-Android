package com.zhelearn.csustplanet.data.electricity

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room.Room
import com.zhelearn.csustkit.Building
import com.zhelearn.csustkit.Campus
import com.zhelearn.csustkit.CampusCardHelperInterface
import com.zhelearn.csustkit.Room as CampusRoom
import com.zhelearn.csustplanet.data.auth.AuthRepository
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable private data class CachedBuilding(val name: String, val id: String, val campus: String)
@Serializable private data class CachedRoom(val name: String, val id: String, val building: CachedBuilding)
internal class ElectricityLookupException(message: String) : Exception(message)
internal class ElectricityRepository(context: Context, private val auth: AuthRepository, helper: Lazy<CampusCardHelperInterface>) {
    private val helper by helper
    val dao = Room.databaseBuilder(context, ElectricityDatabase::class.java, "electricity.db").build().electricityDao()
    private val cache = PreferenceDataStoreFactory.create(corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { File(context.noBackupFilesDir, "electricity_cache.preferences_pb") })
    private fun key(prefix: String, name: String) = stringPreferencesKey("$prefix:$name")
    private fun Building.cached() = CachedBuilding(name, id, campus.name)
    private fun CachedBuilding.restore() = Building(name, id, Campus.valueOf(campus))
    suspend fun buildings(campus: Campus, useCache: Boolean = true): List<Building> {
        val key = key("buildings", campus.name)
        if (useCache) cache.data.first()[key]?.let { raw -> runCatching { Json.decodeFromString<List<CachedBuilding>>(raw).map { it.restore() } }.getOrNull()?.let { return it } }
        val result = auth.withCampusCardSession { helper.getBuildings(campus) }
        cache.edit { it[key] = Json.encodeToString(result.map { b -> b.cached() }) }
        return result
    }
    suspend fun rooms(building: Building, useCache: Boolean = true): List<CampusRoom> {
        val key = key("rooms", "${building.campus.name}:${building.id}")
        if (useCache) cache.data.first()[key]?.let { raw -> runCatching { Json.decodeFromString<List<CachedRoom>>(raw).map { CampusRoom(it.name, it.id, it.building.restore()) } }.getOrNull()?.let { return it } }
        val result = auth.withCampusCardSession { helper.getRooms(building) }
        cache.edit { it[key] = Json.encodeToString(result.map { room -> CachedRoom(room.name, room.id, room.building.cached()) }) }
        return result
    }
    suspend fun query(dorm: Dorm) {
        val campus = Campus.entries.firstOrNull { it.name == dorm.campus } ?: throw ElectricityLookupException("未找到校区")
        val building = buildings(campus).firstOrNull { it.name == dorm.building } ?: throw ElectricityLookupException("未找到楼栋")
        val room = rooms(building).firstOrNull { it.name == dorm.room } ?: throw ElectricityLookupException("未找到宿舍")
        val amount = auth.withCampusCardSession { helper.getElectricity(room) }
        dao.saveReading(dorm.id, amount, System.currentTimeMillis())
    }
}
