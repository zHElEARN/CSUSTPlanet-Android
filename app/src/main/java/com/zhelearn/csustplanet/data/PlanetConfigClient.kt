package com.zhelearn.csustplanet.data

import android.os.Build
import com.zhelearn.csustplanet.BuildConfig
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

internal class PlanetConfigClient(
    private val host: String = BuildConfig.PLANET_API_HOST,
    private val timeoutMillis: Int = 0,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val userAgent =
        "CSUSTPlanet/${BuildConfig.VERSION_NAME} (${BuildConfig.APPLICATION_ID}; build:${BuildConfig.VERSION_CODE}; Android ${Build.VERSION.RELEASE})"

    suspend inline fun <reified T> get(path: String): T = withContext(Dispatchers.IO) {
        val connection = URL("${host.trimEnd('/')}$path").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = timeoutMillis
            connection.readTimeout = timeoutMillis
            connection.setRequestProperty("User-Agent", userAgent)
            val status = connection.responseCode
            if (status !in 200..299) throw IOException("HTTP $status")
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            json.decodeFromString<T>(body)
        } finally {
            connection.disconnect()
        }
    }
}
