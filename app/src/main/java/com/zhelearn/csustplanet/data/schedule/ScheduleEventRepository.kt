package com.zhelearn.csustplanet.data.schedule

import android.content.Context
import com.zhelearn.csustplanet.data.chaoxing.ChaoxingAssignmentsRepository
import com.zhelearn.csustplanet.data.electricity.ElectricityRepository
import com.zhelearn.csustplanet.data.exams.ExamScheduleRepository
import com.zhelearn.csustplanet.data.mooc.MoocRepository
import com.zhelearn.csustplanet.data.physics.PhysicsRepository
import java.time.ZonedDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

internal class ScheduleEventRepository(
    context: Context,
    courses: CourseScheduleRepository,
    physics: PhysicsRepository,
    exams: ExamScheduleRepository,
    mooc: MoocRepository,
    chaoxing: ChaoxingAssignmentsRepository,
    electricity: ElectricityRepository,
) {
    val customEvents = CustomScheduleEventStore(CustomScheduleEventDatabase.build(context))

    private val cachedEvents = combine(
        courses.activeCourseSchedule.map(::courseEvents).flowOn(Dispatchers.Default),
        physics.cachedSchedule.map { physicsEvents(it?.value.orEmpty()) }.flowOn(Dispatchers.Default),
        exams.cachedExams.map { examEvents(it?.value.orEmpty()) }.flowOn(Dispatchers.Default),
        mooc.cachedGroups.map { assignmentEvents(it?.value.orEmpty()) }.flowOn(Dispatchers.Default),
        chaoxing.cachedAssignments.map { chaoxingEvents(it?.value.orEmpty()) }.flowOn(Dispatchers.Default),
    ) { courseEvents, physicsEvents, examEvents, assignmentEvents, chaoxingEvents ->
        mergeScheduleEvents(courseEvents, physicsEvents, examEvents, assignmentEvents, chaoxingEvents)
    }

    private val electricityEvents = combine(
        electricity.dao.observeDorms(),
        electricity.dao.observeRecent(ZonedDateTime.now().minusMonths(3).toInstant().toEpochMilli()),
    ) { dorms, readings ->
        val cutoff = ZonedDateTime.now().minusMonths(3).toInstant().toEpochMilli()
        electricityEvents(dorms, readings.filter { it.time >= cutoff })
    }.flowOn(Dispatchers.Default).catch { error ->
        if (error is CancellationException) throw error
        emit(emptyList())
    }

    private val customScheduleEvents = customEvents.events
        .map(::customScheduleEvents)
        .flowOn(Dispatchers.Default)
        .catch { error ->
            if (error is CancellationException) throw error
            emit(emptyList())
        }

    val events = combine(cachedEvents, electricityEvents, customScheduleEvents) { cached, electricity, custom ->
        mergeScheduleEvents(cached, electricity, custom)
    }.flowOn(Dispatchers.Default)
}
