package com.zhelearn.csustplanet.data.notification

import com.zhelearn.csustplanet.data.schedule.ScheduleEventKind
import kotlinx.serialization.Serializable

@Serializable
internal data class ScheduleNotificationRule(
    val isEnabled: Boolean = true,
    val leadTime: ReminderLeadTime,
) {
    companion object {
        val maxLeadTime: ReminderLeadTime = ReminderLeadTime.days(7)

        val leadTimePresets: List<ReminderLeadTime> = listOf(
            ReminderLeadTime.atTime,
            ReminderLeadTime.minutes(5),
            ReminderLeadTime.minutes(10),
            ReminderLeadTime.minutes(15),
            ReminderLeadTime.minutes(20),
            ReminderLeadTime.minutes(30),
            ReminderLeadTime.hours(1),
            ReminderLeadTime.hours(2),
            ReminderLeadTime.hours(6),
            ReminderLeadTime.hours(12),
            ReminderLeadTime.days(1),
            ReminderLeadTime.days(2),
        )

        fun defaults(kind: ScheduleEventKind): ScheduleNotificationRule {
            val leadTime = when (kind) {
                ScheduleEventKind.Course -> ReminderLeadTime.minutes(20)
                ScheduleEventKind.Custom -> ReminderLeadTime.minutes(15)
                ScheduleEventKind.PhysicsExperiment -> ReminderLeadTime.minutes(30)
                ScheduleEventKind.Exam,
                ScheduleEventKind.Assignment,
                ScheduleEventKind.ChaoxingAssignment -> ReminderLeadTime.hours(1)
                ScheduleEventKind.Electricity -> ReminderLeadTime.days(1)
            }
            return ScheduleNotificationRule(isEnabled = true, leadTime = leadTime)
        }
    }
}
