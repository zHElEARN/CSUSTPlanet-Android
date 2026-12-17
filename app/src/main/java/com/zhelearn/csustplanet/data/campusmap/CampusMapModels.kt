package com.zhelearn.csustplanet.data.campusmap

import com.zhelearn.csustkit.Campus
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asinh
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

internal val Campus.mapCenter: NormalizedPoint
    get() = when (this) {
        Campus.JINPENLING -> CampusMapProjection.latLngToNormalized(28.154679492037516, 112.97786900346351)
        Campus.YUNTANG -> CampusMapProjection.latLngToNormalized(28.06667705205599, 113.00821135314567)
    }

internal enum class MapTileLayer(val preferenceValue: String) {
    AmapStandard("amap_standard"),
    AmapSatellite("amap_satellite"),
    Tencent("tencent"),
}

internal data class GeoPoint(val lat: Double, val lng: Double)

internal data class NormalizedPoint(val x: Double, val y: Double)

internal data class CampusBuilding(
    val id: String,
    val name: String,
    val category: String,
    val campus: String,
    val polygon: List<NormalizedPoint>,
    val center: NormalizedPoint,
)

internal object CampusMapProjection {
    private const val EARTH_RADIUS = 6378245.0
    private const val ECCENTRICITY_SQ = 0.00669342162296594323

    // 全部校区默认中心（介于云塘与金盆岭之间，与 iOS 对齐）
    val allCampusesCenter: NormalizedPoint = latLngToNormalized(lat = 28.1106, lng = 112.993)

    fun wgs84ToGcj02(lat: Double, lng: Double): GeoPoint {
        if (isOutOfChina(lat, lng)) return GeoPoint(lat, lng)
        val dx = lng - 105.0
        val dy = lat - 35.0
        var dLat = transformLat(dx, dy)
        var dLng = transformLng(dx, dy)
        val radLat = lat / 180.0 * PI
        val sinLat = sin(radLat)
        val magic = 1.0 - ECCENTRICITY_SQ * sinLat * sinLat
        val sqrtMagic = sqrt(magic)
        dLat = (dLat * 180.0) / ((EARTH_RADIUS * (1.0 - ECCENTRICITY_SQ)) / (magic * sqrtMagic) * PI)
        dLng = (dLng * 180.0) / (EARTH_RADIUS / sqrtMagic * cos(radLat) * PI)
        return GeoPoint(lat + dLat, lng + dLng)
    }

    fun latLngToNormalized(lat: Double, lng: Double): NormalizedPoint {
        val x = (lng + 180.0) / 360.0
        val latRad = Math.toRadians(lat)
        val y = (1.0 - asinh(tan(latRad)) / PI) / 2.0
        return NormalizedPoint(x.coerceIn(0.0, 1.0), y.coerceIn(0.0, 1.0))
    }

    private fun isOutOfChina(lat: Double, lng: Double): Boolean =
        lng < 72.004 || lng > 137.8347 || lat < 0.8293 || lat > 55.8271

    private fun transformLat(x: Double, y: Double): Double {
        var ret = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(y * PI) + 40.0 * sin(y / 3.0 * PI)) * 2.0 / 3.0
        ret += (160.0 * sin(y / 12.0 * PI) + 320.0 * sin(y * PI / 30.0)) * 2.0 / 3.0
        return ret
    }

    private fun transformLng(x: Double, y: Double): Double {
        var ret = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(x * PI) + 40.0 * sin(x / 3.0 * PI)) * 2.0 / 3.0
        ret += (150.0 * sin(x / 12.0 * PI) + 300.0 * sin(x / 30.0 * PI)) * 2.0 / 3.0
        return ret
    }
}
