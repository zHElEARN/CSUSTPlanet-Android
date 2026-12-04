package com.zhelearn.csustplanet.data.notification

import kotlinx.serialization.Serializable

@Serializable
internal data class ReminderLeadTime(val totalMinutes: Int) : Comparable<ReminderLeadTime> {
    init {
        require(totalMinutes >= 0) { "totalMinutes must be non-negative" }
    }

    val days: Int get() = totalMinutes / MINUTES_PER_DAY
    val hours: Int get() = (totalMinutes % MINUTES_PER_DAY) / MINUTES_PER_HOUR
    val minutes: Int get() = totalMinutes % MINUTES_PER_HOUR
    val durationMillis: Long get() = totalMinutes.toLong() * 60_000L

    fun clamped(maxLeadTime: ReminderLeadTime): ReminderLeadTime =
        ReminderLeadTime(totalMinutes.coerceIn(0, maxLeadTime.totalMinutes))

    override fun compareTo(other: ReminderLeadTime): Int = totalMinutes.compareTo(other.totalMinutes)

    companion object {
        const val MINUTES_PER_HOUR = 60
        const val MINUTES_PER_DAY = 1440

        val atTime = ReminderLeadTime(0)

        fun of(days: Int = 0, hours: Int = 0, minutes: Int = 0): ReminderLeadTime =
            ReminderLeadTime((days * MINUTES_PER_DAY + hours * MINUTES_PER_HOUR + minutes).coerceAtLeast(0))

        fun minutes(value: Int): ReminderLeadTime = ReminderLeadTime(value.coerceAtLeast(0))
        fun hours(value: Int): ReminderLeadTime = ReminderLeadTime((value * MINUTES_PER_HOUR).coerceAtLeast(0))
        fun days(value: Int): ReminderLeadTime = ReminderLeadTime((value * MINUTES_PER_DAY).coerceAtLeast(0))
    }
}
