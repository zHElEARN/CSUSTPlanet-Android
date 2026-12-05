package com.zhelearn.csustplanet.data.alarm

import java.time.Instant

internal interface AlarmTask {
    val id: String
    val requiresExactAlarm: Boolean get() = true
    suspend fun nextTriggerTime(now: Instant): Instant?
    suspend fun onAlarm(now: Instant)
    suspend fun onResync(now: Instant)
}
