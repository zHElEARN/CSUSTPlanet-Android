package com.zhelearn.csustplanet.data.calendar

import com.zhelearn.csustplanet.BuildConfig
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class SchoolCalendar(val semesterCode: String, val title: String, val subtitle: String)

@Serializable
internal data class SemesterCalendarConfig(
    val semesterCode: String,
    val title: String,
    val subtitle: String,
    val calendarStart: String,
    val calendarEnd: String,
    val semesterStart: String,
    val semesterEnd: String,
    val notes: List<CalendarNote>,
    val customWeekRanges: List<CalendarWeekRange>,
)

@Serializable internal data class CalendarNote(val row: Int, val content: String, val needNumber: Boolean? = null)
@Serializable internal data class CalendarWeekRange(val startRow: Int, val endRow: Int, val content: String)

internal class SchoolCalendarRepository(private val host: String = BuildConfig.PLANET_API_HOST) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun calendars(): List<SchoolCalendar> = json.decodeFromString(request("/v1/config/semester-calendars"))
    suspend fun calendar(semester: String): SemesterCalendarConfig =
        json.decodeFromString(request("/v1/config/semester-calendars/$semester"))

    private suspend fun request(path: String): String = withContext(Dispatchers.IO) {
        val connection = URL("$host$path").openConnection() as HttpURLConnection
        try {
            val stream = if (connection.responseCode >= 400) connection.errorStream else connection.inputStream
            (stream ?: throw IOException("HTTP ${connection.responseCode}")).bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
