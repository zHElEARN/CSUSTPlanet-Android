package com.zhelearn.csustplanet.ui.features.campusmap

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SportsBasketball
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.vector.ImageVector
import com.zhelearn.csustplanet.data.campusmap.MapTileLayer
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Cache
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import ovh.plrapps.mapcompose.api.addLayer
import ovh.plrapps.mapcompose.api.removeAllLayers
import ovh.plrapps.mapcompose.api.setColorFilterProvider
import ovh.plrapps.mapcompose.api.setMapBackground
import ovh.plrapps.mapcompose.core.ColorFilterProvider
import ovh.plrapps.mapcompose.core.TileStreamProvider
import ovh.plrapps.mapcompose.ui.state.MapState

internal const val MAP_MAX_ZOOM = 18
internal const val MAP_LEVEL_COUNT = MAP_MAX_ZOOM + 1
internal const val MAP_TILE_SIZE = 256
internal const val MAP_FULL_SIZE = MAP_TILE_SIZE shl MAP_MAX_ZOOM
internal const val MAP_MIN_SCALE = 1.0 / (1 shl 7)
internal const val MAP_MAX_SCALE = 4.0

internal const val ALL_CAMPUSES_SCALE = 0.08
internal const val YUNTANG_SCALE = 0.72
internal const val JINPENLING_SCALE = 0.85
internal const val BUILDING_FOCUS_SCALE = 1.65
internal const val BUILDING_LABEL_MIN_SCALE = 0.45

private val AmapLightBackground = Color(0xFFF2EFE9)
private val AmapDarkBackground = Color(0xFF232327)
private val SatelliteBackground = Color(0xFF14181C)
private val TencentLightBackground = Color(0xFFE8EFEC)
private val TencentDarkBackground = Color(0xFF1A2224)

// invert(100%) -> hue-rotate(180deg) -> 压暗提底偏冷灰，让水系/绿地保持自然色调且背景贴合深色主题
private val DarkAmapColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.4936f, -1.2298f, -0.1238f, 0f, 243.3f,
            -0.3664f, -0.3698f, -0.1238f, 0f, 244.3f,
            -0.3664f, -1.2298f, 0.7362f, 0f, 250.3f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

internal fun applyMapTileLayer(
    mapState: MapState,
    client: OkHttpClient,
    layer: MapTileLayer,
    isDark: Boolean,
) {
    mapState.removeAllLayers()
    when (layer) {
        MapTileLayer.AmapStandard -> {
            mapState.setMapBackground(if (isDark) AmapDarkBackground else AmapLightBackground)
            mapState.setColorFilterProvider(
                ColorFilterProvider { _, _, _ -> if (isDark) DarkAmapColorFilter else null },
            )
            mapState.addLayer(amapStandardTileProvider(client))
        }

        MapTileLayer.AmapSatellite -> {
            mapState.setMapBackground(SatelliteBackground)
            mapState.setColorFilterProvider(ColorFilterProvider { _, _, _ -> null })
            mapState.addLayer(amapSatelliteTileProvider(client, style = 6))
            mapState.addLayer(amapSatelliteTileProvider(client, style = 8))
        }

        MapTileLayer.Tencent -> {
            mapState.setMapBackground(if (isDark) TencentDarkBackground else TencentLightBackground)
            mapState.setColorFilterProvider(ColorFilterProvider { _, _, _ -> null })
            mapState.addLayer(tencentTileProvider(client, dark = isDark))
        }
    }
}

internal fun buildingCategoryColor(category: String): Color = when (category) {
    "教学楼" -> Color(0xFFFF9500)
    "图书馆" -> Color(0xFF007AFF)
    "体育" -> Color(0xFF00B4D8)
    "食堂" -> Color(0xFFFF3B30)
    "宿舍", "东苑宿舍", "南苑宿舍", "西苑宿舍" -> Color(0xFF34C759)
    "行政办公" -> Color(0xFFAF52DE)
    "生活休闲" -> Color(0xFFFF2D55)
    else -> Color(0xFF8E8E93)
}

internal fun buildingCategoryIcon(category: String): ImageVector = when (category) {
    "教学楼" -> Icons.Rounded.AccountBalance
    "图书馆" -> Icons.Rounded.LocalLibrary
    "体育" -> Icons.Rounded.SportsBasketball
    "食堂" -> Icons.Rounded.Restaurant
    "宿舍", "东苑宿舍", "南苑宿舍", "西苑宿舍" -> Icons.Rounded.Bed
    "行政办公" -> Icons.Rounded.Work
    "生活休闲" -> Icons.Rounded.LocalCafe
    else -> Icons.Rounded.Apartment
}

internal object CampusMapTileClient {
    @Volatile
    private var instance: OkHttpClient? = null

    fun get(context: Context): OkHttpClient = instance ?: synchronized(this) {
        instance ?: OkHttpClient.Builder()
            .cache(Cache(context.applicationContext.cacheDir.resolve("campus_map_tiles"), 48L * 1024 * 1024))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
            .also { instance = it }
    }
}

private fun amapStandardTileProvider(client: OkHttpClient): TileStreamProvider =
    TileStreamProvider { row, col, zoomLvl ->
        val server = (col + row) % 4 + 1
        val url = "https://wprd0$server.is.autonavi.com/appmaptile?lang=zh_cn&size=1&scale=2&style=7&x=$col&y=$row&z=$zoomLvl"
        client.fetchBytes(url)?.let(::ByteArrayInputStream)
    }

private fun amapSatelliteTileProvider(client: OkHttpClient, style: Int): TileStreamProvider =
    TileStreamProvider { row, col, zoomLvl ->
        val server = (col + row) % 4 + 1
        val url = "https://webst0$server.is.autonavi.com/appmaptile?style=$style&x=$col&y=$row&z=$zoomLvl"
        client.fetchBytes(url)?.let(::ByteArrayInputStream)
    }

private fun tencentTileProvider(client: OkHttpClient, dark: Boolean): TileStreamProvider {
    val styleId = if (dark) 4 else 1
    return TileStreamProvider { row, col, zoomLvl ->
        val tileCount = 1 shl zoomLvl
        val server = (col + row) % 4
        val tmsY = tileCount - 1 - row
        val url = "https://rt$server.map.gtimg.com/tile?z=$zoomLvl&x=$col&y=$tmsY&styleid=$styleId"
        client.fetchBytes(url)?.let(::ByteArrayInputStream)
    }
}

private suspend fun OkHttpClient.fetchBytes(url: String): ByteArray? =
    suspendCancellableCoroutine { continuation ->
        val call = newCall(Request.Builder().url(url).build())
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resume(null)
            }

            override fun onResponse(call: Call, response: Response) {
                val bytes = runCatching {
                    response.use { res ->
                        if (res.isSuccessful) res.body?.bytes() else null
                    }
                }.getOrNull()
                if (continuation.isActive) continuation.resume(bytes)
            }
        })
    }
