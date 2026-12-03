package com.zhelearn.csustplanet.data.schedule

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal data class CustomScheduleEvent(
    val id: String,
    val title: String,
    val start: Instant,
    val end: Instant,
    val location: String?,
    val notes: String?,
)

internal enum class CustomScheduleEventIssue {
    EmptyTitle,
    InvalidTimeRange,
    NotFound,
}

internal class CustomScheduleEventException(val issue: CustomScheduleEventIssue) : Exception()

internal class CustomScheduleEventStore(database: CustomScheduleEventDatabase) {
    private val dao = database.customScheduleEvents()

    val events: Flow<List<CustomScheduleEvent>> = dao.observeAll().map { entities ->
        entities.map(CustomScheduleEventEntity::toModel)
    }

    suspend fun fetch(id: String): CustomScheduleEvent =
        dao.findById(id)?.toModel() ?: throw CustomScheduleEventException(CustomScheduleEventIssue.NotFound)

    suspend fun save(
        id: String?,
        title: String,
        day: LocalDate,
        startTime: LocalTime,
        endTime: LocalTime,
        location: String?,
        notes: String?,
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) throw CustomScheduleEventException(CustomScheduleEventIssue.EmptyTitle)
        val start = ZonedDateTime.of(day, startTime, schoolZone).toInstant()
        val end = ZonedDateTime.of(day, endTime, schoolZone).toInstant()
        if (start >= end || start.atZone(schoolZone).toLocalDate() != end.atZone(schoolZone).toLocalDate()) {
            throw CustomScheduleEventException(CustomScheduleEventIssue.InvalidTimeRange)
        }
        val cleanLocation = location?.trim()?.takeIf { it.isNotEmpty() }
        val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
        if (id == null) {
            dao.insert(
                CustomScheduleEventEntity(
                    id = UUID.randomUUID().toString(),
                    title = cleanTitle,
                    startMillis = start.toEpochMilli(),
                    endMillis = end.toEpochMilli(),
                    location = cleanLocation,
                    notes = cleanNotes,
                )
            )
        } else {
            val updated = dao.update(
                id = id,
                title = cleanTitle,
                startMillis = start.toEpochMilli(),
                endMillis = end.toEpochMilli(),
                location = cleanLocation,
                notes = cleanNotes,
            )
            if (updated == 0) throw CustomScheduleEventException(CustomScheduleEventIssue.NotFound)
        }
    }

    suspend fun delete(id: String) {
        dao.delete(id)
    }
}

private fun CustomScheduleEventEntity.toModel() = CustomScheduleEvent(
    id = id,
    title = title,
    start = Instant.ofEpochMilli(startMillis),
    end = Instant.ofEpochMilli(endMillis),
    location = location,
    notes = notes,
)
