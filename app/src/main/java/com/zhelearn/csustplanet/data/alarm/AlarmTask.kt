package com.zhelearn.csustplanet.data.alarm

import java.time.Instant

internal interface AlarmTask {
    suspend fun nextTriggerTime(now: Instant): Instant?
    suspend fun onAlarm(now: Instant)
    suspend fun onResync(now: Instant)
}
