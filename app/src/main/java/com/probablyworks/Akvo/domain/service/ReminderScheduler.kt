package com.probablyworks.Akvo.domain.service

import com.probablyworks.Akvo.domain.model.HydrationPlan

interface ReminderScheduler {
    suspend fun replaceSchedule(plan: HydrationPlan)
    suspend fun cancelAll()
}
