package com.probablyworks.Akvo.domain.model

import java.time.Duration

data class HydrationPlan(
    val dailyGoalMl: Int,
    val suggestedDoseMl: Int,
    val interval: Duration,
    val reminders: List<HydrationReminder>,
) {
    val doseCount: Int
        get() = reminders.size
}
