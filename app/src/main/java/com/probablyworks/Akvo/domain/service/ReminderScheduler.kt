package com.probablyworks.Akvo.domain.service

import com.probablyworks.Akvo.domain.model.HydrationPlan
import java.time.Instant

interface ReminderScheduler {
    suspend fun replaceSchedule(plan: HydrationPlan)
    suspend fun refreshSchedule(plan: HydrationPlan)
    suspend fun scheduleOneOff(reminderId: String, amountMl: Int, triggerAt: Instant)
    suspend fun cancelAll()
}
