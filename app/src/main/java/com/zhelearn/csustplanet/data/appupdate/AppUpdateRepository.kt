package com.zhelearn.csustplanet.data.appupdate

import com.zhelearn.csustplanet.data.PlanetConfigClient
import kotlinx.serialization.Serializable

@Serializable
internal data class AppVersion(
    val platform: String,
    val versionCode: Int,
    val versionName: String,
    val isForceUpdate: Boolean,
    val releaseNotes: String,
    val downloadUrl: String,
    val createdAt: String,
)

@Serializable
internal data class AppVersionCheckResult(
    val hasUpdate: Boolean,
    val isForceUpdate: Boolean,
    val latestVersion: AppVersion? = null,
)

internal class AppUpdateRepository {
    private val client = PlanetConfigClient(timeoutMillis = 15_000)

    suspend fun check(currentVersionCode: Int): AppVersionCheckResult =
        client.get("/v2/config/app-versions/check?platform=android&currentVersionCode=$currentVersionCode")
}
