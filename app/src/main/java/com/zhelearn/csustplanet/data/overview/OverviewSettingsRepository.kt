package com.zhelearn.csustplanet.data.overview

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import java.io.IOException
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.map
import kotlin.time.Duration.Companion.milliseconds

internal enum class OverviewCard(val id: String) {
    Course("course"), Grade("grade"), Dorm("dorm"), Assignments("assignment"),
    ChaoxingAssignments("chaoxingAssignment"), Exam("exam"), Announcement("announcement"),
}

internal data class OverviewSettings(
    val order: List<OverviewCard> = OverviewCard.entries,
    val hiddenCards: Set<OverviewCard> = emptySet(),
    val gradeHidden: Boolean = false,
    val dormHidden: Boolean = false,
    val autoSortEnabled: Boolean = true,
) {
    val visibleCards: List<OverviewCard>
        get() = order.filterNot { it in hiddenCards }
}

internal class OverviewSettingsRepository(context: Context) {
    private val store = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { context.preferencesDataStoreFile("overview_settings") },
    )
    private val orderKey = stringPreferencesKey("card_order")
    private val hiddenCardsKey = stringSetPreferencesKey("hidden_cards")
    private val gradeKey = booleanPreferencesKey("grade_hidden")
    private val dormKey = booleanPreferencesKey("dorm_hidden")
    private val autoSortKey = booleanPreferencesKey("auto_sort_enabled")

    val settings = store.data.map { values ->
        val ids = values[orderKey]?.split(',')
        val order = ids?.takeIf { it.size == OverviewCard.entries.size }
            ?.mapNotNull { id -> OverviewCard.entries.find { it.id == id } }
            ?.takeIf { it.size == OverviewCard.entries.size && it.distinct().size == OverviewCard.entries.size }
            ?: OverviewCard.entries
        val hiddenCards = values[hiddenCardsKey]
            ?.mapNotNull { id -> OverviewCard.entries.find { it.id == id } }
            ?.toSet()
            ?: emptySet()
        OverviewSettings(
            order = order,
            hiddenCards = hiddenCards,
            gradeHidden = values[gradeKey] ?: false,
            dormHidden = values[dormKey] ?: false,
            autoSortEnabled = values[autoSortKey] ?: true,
        ) as OverviewSettings?
    }.retryWhen { error, _ ->
        if (error is IOException) {
            emit(null)
            delay(2_000.milliseconds)
            true
        } else false
    }

    suspend fun setOrder(order: List<OverviewCard>) {
        require(order.size == OverviewCard.entries.size && order.toSet().size == OverviewCard.entries.size)
        store.edit { it[orderKey] = order.joinToString(",") { card -> card.id } }
    }

    suspend fun setCardHidden(card: OverviewCard, hidden: Boolean) {
        store.edit { values ->
            val current = values[hiddenCardsKey]?.toMutableSet() ?: mutableSetOf()
            if (hidden) current.add(card.id) else current.remove(card.id)
            values[hiddenCardsKey] = current
        }
    }

    suspend fun setGradeHidden(hidden: Boolean) { store.edit { it[gradeKey] = hidden } }
    suspend fun setDormHidden(hidden: Boolean) { store.edit { it[dormKey] = hidden } }
    suspend fun setAutoSortEnabled(enabled: Boolean) { store.edit { it[autoSortKey] = enabled } }

    suspend fun reset() {
        store.edit { values ->
            values.remove(orderKey)
            values.remove(hiddenCardsKey)
            values.remove(gradeKey)
            values.remove(dormKey)
            values.remove(autoSortKey)
        }
    }
}
