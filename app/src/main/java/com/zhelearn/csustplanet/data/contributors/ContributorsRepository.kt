package com.zhelearn.csustplanet.data.contributors

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class Contributor(
    val url: String,
    val username: String,
    @SerialName("display_name") val displayName: String? = null,
) {
    val title: String
        get() = displayName?.takeIf { it.isNotBlank() } ?: username

    val subtitle: String
        get() = "@$username"

    val avatarUrl: String
        get() = "https://github.com/$username.png?size=96"

    val initial: String
        get() = title.firstOrNull()?.uppercase() ?: "?"
}

internal class ContributorsRepository(context: Context) {
    private val assets = context.applicationContext.assets
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile
    private var cached: List<Contributor>? = null

    suspend fun load(): List<Contributor> = withContext(Dispatchers.IO) {
        cached ?: assets.open("contributors.json").bufferedReader().use { reader ->
            json.decodeFromString<List<Contributor>>(reader.readText()).also { cached = it }
        }
    }
}
