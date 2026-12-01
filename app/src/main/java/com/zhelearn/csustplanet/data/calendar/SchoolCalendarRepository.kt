package com.zhelearn.csustplanet.data.calendar

import com.zhelearn.csustplanet.BuildConfig
import com.zhelearn.csustplanet.data.PlanetConfigClient
import kotlinx.serialization.Serializable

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

internal class SchoolCalendarRepository(host: String = BuildConfig.PLANET_API_HOST) {
    private val client = PlanetConfigClient(host)

    suspend fun calendars(): List<SchoolCalendar> = client.get("/v1/config/semester-calendars")
    suspend fun calendar(semester: String): SemesterCalendarConfig =
        client.get("/v1/config/semester-calendars/$semester")
}
