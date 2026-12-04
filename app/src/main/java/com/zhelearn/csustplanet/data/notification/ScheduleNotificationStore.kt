package com.zhelearn.csustplanet.data.notification

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zhelearn.csustplanet.data.schedule.ScheduleEventKind
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.scheduleNotificationDataStore by preferencesDataStore(
    name = "schedule_notifications",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

private val enabledKey = booleanPreferencesKey("enabled")
private val rulesJsonKey = stringPreferencesKey("rules_json")
private val watermarkMillisKey = longPreferencesKey("watermark_millis")
private val deliveredKeysKey = stringSetPreferencesKey("delivered_keys")
private val notificationPermissionRequestedKey = booleanPreferencesKey("notification_permission_requested")

private const val DELIVERED_RETENTION_MILLIS = 48L * 60L * 60L * 1000L

internal data class ScheduleNotificationPreferences(
    val isEnabled: Boolean = false,
    val customRules: Map<ScheduleEventKind, ScheduleNotificationRule> = emptyMap(),
    val watermarkMillis: Long = 0L,
    val deliveredKeys: Set<String> = emptySet(),
    val notificationPermissionRequested: Boolean = false,
) {
    fun rule(kind: ScheduleEventKind): ScheduleNotificationRule =
        customRules[kind] ?: ScheduleNotificationRule.defaults(kind)

    val hasCustomRules: Boolean
        get() = ScheduleEventKind.entries.any { rule(it) != ScheduleNotificationRule.defaults(it) }
}

internal class ScheduleNotificationStore(context: Context) {
    private val dataStore = context.applicationContext.scheduleNotificationDataStore
    private val json = Json { ignoreUnknownKeys = true }

    val preferences: Flow<ScheduleNotificationPreferences> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map(::decodePreferences)

    suspend fun read(): ScheduleNotificationPreferences = preferences.first()

    suspend fun setEnabled(enabled: Boolean, watermark: Instant? = null) {
        dataStore.edit { prefs ->
            prefs[enabledKey] = enabled
            if (watermark != null) {
                prefs[watermarkMillisKey] = watermark.toEpochMilli()
            }
        }
    }

    suspend fun setRule(kind: ScheduleEventKind, rule: ScheduleNotificationRule, watermark: Instant? = null) {
        val normalized = rule.copy(leadTime = rule.leadTime.clamped(ScheduleNotificationRule.maxLeadTime))
        dataStore.edit { prefs ->
            val current = decodeRules(prefs[rulesJsonKey]).toMutableMap()
            if (normalized == ScheduleNotificationRule.defaults(kind)) {
                current.remove(kind)
            } else {
                current[kind] = normalized
            }
            writeRules(prefs, current)
            if (watermark != null) {
                prefs[watermarkMillisKey] = watermark.toEpochMilli()
            }
        }
    }

    suspend fun resetRules(watermark: Instant? = null) {
        dataStore.edit { prefs ->
            prefs.remove(rulesJsonKey)
            if (watermark != null) {
                prefs[watermarkMillisKey] = watermark.toEpochMilli()
            }
        }
    }

    suspend fun setWatermark(watermark: Instant) {
        dataStore.edit { prefs ->
            prefs[watermarkMillisKey] = watermark.toEpochMilli()
        }
    }

    suspend fun recordDeliveredAndAdvanceWatermark(newKeys: Collection<String>, watermark: Instant) {
        val nowMillis = watermark.toEpochMilli()
        val cutoffMillis = nowMillis - DELIVERED_RETENTION_MILLIS
        dataStore.edit { prefs ->
            val existing = prefs[deliveredKeysKey].orEmpty()
            val merged = buildSet {
                existing.forEach { key ->
                    val triggerMillis = key.substringBefore('|').toLongOrNull()
                    if (triggerMillis != null && triggerMillis >= cutoffMillis) add(key)
                }
                addAll(newKeys)
            }
            prefs[deliveredKeysKey] = merged
            prefs[watermarkMillisKey] = nowMillis
        }
    }

    suspend fun markNotificationPermissionRequested() {
        dataStore.edit { prefs ->
            prefs[notificationPermissionRequestedKey] = true
        }
    }

    private fun decodePreferences(prefs: Preferences): ScheduleNotificationPreferences =
        ScheduleNotificationPreferences(
            isEnabled = prefs[enabledKey] ?: false,
            customRules = decodeRules(prefs[rulesJsonKey]),
            watermarkMillis = prefs[watermarkMillisKey] ?: 0L,
            deliveredKeys = prefs[deliveredKeysKey].orEmpty(),
            notificationPermissionRequested = prefs[notificationPermissionRequestedKey] ?: false,
        )

    private fun decodeRules(raw: String?): Map<ScheduleEventKind, ScheduleNotificationRule> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val map = json.decodeFromString<Map<String, ScheduleNotificationRule>>(raw)
            buildMap {
                map.forEach { (name, rule) ->
                    ScheduleEventKind.entries.firstOrNull { it.name == name }?.let { kind ->
                        put(kind, rule.copy(leadTime = rule.leadTime.clamped(ScheduleNotificationRule.maxLeadTime)))
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun writeRules(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        rules: Map<ScheduleEventKind, ScheduleNotificationRule>,
    ) {
        if (rules.isEmpty()) {
            prefs.remove(rulesJsonKey)
        } else {
            val serialized = rules.entries.associate { (kind, rule) -> kind.name to rule }
            prefs[rulesJsonKey] = json.encodeToString(serialized)
        }
    }
}
