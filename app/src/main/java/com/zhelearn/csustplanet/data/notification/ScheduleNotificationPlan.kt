package com.zhelearn.csustplanet.data.notification

import com.zhelearn.csustplanet.data.schedule.ScheduleEvent
import com.zhelearn.csustplanet.data.schedule.ScheduleEventKind
import com.zhelearn.csustplanet.data.schedule.ScheduleText
import java.time.Duration
import java.time.Instant

internal data class ScheduleNotificationDraft(
    val identifier: String,
    val eventId: String,
    val kind: ScheduleEventKind,
    val eventTime: Instant,
    val eventEndTime: Instant?,
    val triggerTime: Instant,
    val title: ScheduleText,
    val subtitle: String?,
    val location: String?,
) {
    val deliveryKey: String get() = "${triggerTime.toEpochMilli()}|$eventId"
}

internal object ScheduleNotificationPlan {
    private val pointEventGracePeriod: Duration = Duration.ofMinutes(15)

    fun makeDrafts(
        events: List<ScheduleEvent>,
        rules: Map<ScheduleEventKind, ScheduleNotificationRule>,
    ): List<ScheduleNotificationDraft> = events.mapNotNull { event ->
        val rule = rules[event.kind] ?: ScheduleNotificationRule.defaults(event.kind)
        if (!rule.isEnabled) return@mapNotNull null

        val triggerTime = event.start.minusMillis(rule.leadTime.durationMillis)
        ScheduleNotificationDraft(
            identifier = "schedule.${event.kind.name}.${event.id}",
            eventId = event.id,
            kind = event.kind,
            eventTime = event.start,
            eventEndTime = event.end,
            triggerTime = triggerTime,
            title = event.title,
            subtitle = event.subtitle,
            location = event.location,
        )
    }.sortedWith(compareBy<ScheduleNotificationDraft> { it.triggerTime }.thenBy { it.identifier })

    fun nextTriggerTime(
        events: List<ScheduleEvent>,
        rules: Map<ScheduleEventKind, ScheduleNotificationRule>,
        watermark: Instant,
        now: Instant,
    ): Instant? {
        val floor = if (watermark.isAfter(now)) watermark else now
        return makeDrafts(events, rules)
            .firstOrNull { it.triggerTime.isAfter(floor) }
            ?.triggerTime
    }

    fun dueDrafts(
        events: List<ScheduleEvent>,
        rules: Map<ScheduleEventKind, ScheduleNotificationRule>,
        watermark: Instant,
        now: Instant,
        deliveredKeys: Set<String>,
    ): List<ScheduleNotificationDraft> = makeDrafts(events, rules).filter { draft ->
        draft.triggerTime.isAfter(watermark) &&
            !draft.triggerTime.isAfter(now) &&
            !isStale(draft, now) &&
            draft.deliveryKey !in deliveredKeys
    }

    private fun isStale(draft: ScheduleNotificationDraft, now: Instant): Boolean {
        val end = draft.eventEndTime
        return if (end != null) {
            !now.isBefore(end)
        } else {
            now.isAfter(draft.eventTime.plus(pointEventGracePeriod))
        }
    }
}
