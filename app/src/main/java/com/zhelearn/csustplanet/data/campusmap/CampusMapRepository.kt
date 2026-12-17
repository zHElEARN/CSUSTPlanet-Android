package com.zhelearn.csustplanet.data.campusmap

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.zhelearn.csustkit.Campus
import com.zhelearn.csustplanet.BuildConfig
import com.zhelearn.csustplanet.data.PlanetConfigClient
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class CampusMapGeoJson(
    val type: String,
    val features: List<CampusMapFeature>,
)

@Serializable
private data class CampusMapFeature(
    val type: String,
    val properties: CampusMapFeatureProperties,
    val geometry: CampusMapFeatureGeometry,
)

@Serializable
private data class CampusMapFeatureProperties(
    val name: String,
    val category: String,
    val campus: String,
)

@Serializable
private data class CampusMapFeatureGeometry(
    val type: String,
    val coordinates: List<List<List<Double>>>,
)

internal class CampusMapRepository(
    context: Context,
    host: String = BuildConfig.PLANET_API_HOST,
) {
    private val appContext = context.applicationContext
    private val client = PlanetConfigClient(host)
    private val json = Json { ignoreUnknownKeys = true }
    private val cacheFile = File(appContext.cacheDir, "campus_map.json")
    private val preferencesStore = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { File(appContext.noBackupFilesDir, "campus_map.preferences_pb") },
    )
    private val selectedCampusKey = stringPreferencesKey("selected_campus")
    private val tileLayerKey = stringPreferencesKey("tile_layer")

    private val preferences = preferencesStore.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }

    suspend fun readPreferences(): Pair<Campus?, MapTileLayer> {
        val prefs = preferences.first()
        val campus = prefs[selectedCampusKey]?.let { raw ->
            Campus.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
        }
        val layer = prefs[tileLayerKey]?.let { raw ->
            MapTileLayer.entries.firstOrNull { it.preferenceValue == raw }
        } ?: MapTileLayer.AmapStandard
        return campus to layer
    }

    suspend fun setSelectedCampus(campus: Campus?) {
        preferencesStore.edit { prefs ->
            if (campus == null) {
                prefs.remove(selectedCampusKey)
            } else {
                prefs[selectedCampusKey] = campus.name
            }
        }
    }

    suspend fun setTileLayer(layer: MapTileLayer) {
        preferencesStore.edit { prefs ->
            prefs[tileLayerKey] = layer.preferenceValue
        }
    }

    suspend fun readCachedBuildings(): List<CampusBuilding> = withContext(Dispatchers.IO) {
        if (!cacheFile.exists()) return@withContext emptyList()
        runCatching {
            val geoJson = json.decodeFromString<CampusMapGeoJson>(cacheFile.readText())
            geoJson.toBuildings()
        }.getOrDefault(emptyList())
    }

    suspend fun fetchBuildings(): List<CampusBuilding> = withContext(Dispatchers.IO) {
        val geoJson = client.get<CampusMapGeoJson>("/v1/config/campus-map")
        runCatching {
            cacheFile.writeText(json.encodeToString(CampusMapGeoJson.serializer(), geoJson))
        }
        geoJson.toBuildings()
    }

    private fun CampusMapGeoJson.toBuildings(): List<CampusBuilding> =
        features.mapNotNull { feature ->
            val firstRing = feature.geometry.coordinates.firstOrNull().orEmpty()
            val gcjPoints = firstRing.mapNotNull { coord ->
                if (coord.size < 2) null
                else CampusMapProjection.wgs84ToGcj02(lat = coord[1], lng = coord[0])
            }
            if (gcjPoints.isEmpty()) return@mapNotNull null

            val polygon = gcjPoints.map { CampusMapProjection.latLngToNormalized(it.lat, it.lng) }
            val closedPolygon = if (polygon.size >= 3 && polygon.first() != polygon.last()) {
                polygon + polygon.first()
            } else {
                polygon
            }

            // Use unique vertices for centroid calculation when ring is closed.
            val centroidSource = if (gcjPoints.size > 1 && gcjPoints.first() == gcjPoints.last()) {
                gcjPoints.dropLast(1)
            } else {
                gcjPoints
            }
            val avgLat = centroidSource.sumOf { it.lat } / centroidSource.size
            val avgLng = centroidSource.sumOf { it.lng } / centroidSource.size
            val center = CampusMapProjection.latLngToNormalized(avgLat, avgLng)

            CampusBuilding(
                id = "${feature.properties.name}|${feature.properties.campus}",
                name = feature.properties.name,
                category = feature.properties.category,
                campus = feature.properties.campus,
                polygon = closedPolygon,
                center = center,
            )
        }
}
