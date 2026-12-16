package com.zhelearn.csustplanet.data.schedule

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Serializable
internal enum class CourseScheduleFontWeight {
    Regular,
    Medium,
    SemiBold,
    Bold,
}

@Serializable
internal data class CourseScheduleTextStyle(
    val fontSizeSp: Int,
    val weight: CourseScheduleFontWeight = CourseScheduleFontWeight.Regular,
    /** 0 表示不限制行数 */
    val maxLines: Int = 0,
)

@Serializable
internal data class CourseScheduleDisplaySettings(
    val sectionHeightDp: Int = 60,
    val courseName: CourseScheduleTextStyle = CourseScheduleTextStyle(
        fontSizeSp = 11,
        weight = CourseScheduleFontWeight.Bold,
    ),
    val isClassroomVisible: Boolean = true,
    val classroom: CourseScheduleTextStyle = CourseScheduleTextStyle(fontSizeSp = 10),
    val isTeacherVisible: Boolean = true,
    val teacher: CourseScheduleTextStyle = CourseScheduleTextStyle(fontSizeSp = 10),
) {
    companion object {
        const val SECTION_HEIGHT_STEP = 2
        val SECTION_HEIGHT_RANGE = 44..100
        val COURSE_NAME_FONT_SIZE_RANGE = 8..19
        val DETAIL_FONT_SIZE_RANGE = 8..17
        val LINE_LIMIT_OPTIONS = listOf(0, 1, 2, 3, 4)

        val Default = CourseScheduleDisplaySettings()
    }
}

private val displaySettingsJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

internal class CourseScheduleDisplaySettingsStore(context: Context) {
    private val store = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { context.preferencesDataStoreFile("course_schedule_display_settings") },
    )
    private val configKey = stringPreferencesKey("config")

    val settings: Flow<CourseScheduleDisplaySettings> = store.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { preferences ->
            val encoded = preferences[configKey] ?: return@map CourseScheduleDisplaySettings.Default
            try {
                displaySettingsJson.decodeFromString<CourseScheduleDisplaySettings>(encoded)
            } catch (_: SerializationException) {
                CourseScheduleDisplaySettings.Default
            }
        }
        .distinctUntilChanged()

    suspend fun update(value: CourseScheduleDisplaySettings) {
        store.edit { preferences ->
            if (value == CourseScheduleDisplaySettings.Default) {
                preferences.remove(configKey)
            } else {
                preferences[configKey] = displaySettingsJson.encodeToString(value)
            }
        }
    }
}
