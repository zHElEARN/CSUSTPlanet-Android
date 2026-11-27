package com.zhelearn.csustplanet.data.licenses

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class LicenseText(val name: String, val text: String? = null)

@Serializable
internal data class OpenSourceLicense(val id: String, val name: String, val licenses: List<LicenseText>)

@Serializable
private data class LicenseCatalog(val libraries: List<OpenSourceLicense>)

internal class OpenSourceLicensesRepository(context: Context) {
    private val assets = context.applicationContext.assets
    private val json = Json { ignoreUnknownKeys = true }
    private var cached: List<OpenSourceLicense>? = null

    suspend fun load(): List<OpenSourceLicense> = withContext(Dispatchers.IO) {
        cached ?: assets.open("open_source_licenses.json").bufferedReader().use { reader ->
            json.decodeFromString<LicenseCatalog>(reader.readText()).libraries.also { cached = it }
        }
    }
}
