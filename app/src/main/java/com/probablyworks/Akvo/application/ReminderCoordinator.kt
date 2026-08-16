package com.probablyworks.Akvo.application

import com.probablyworks.Akvo.domain.model.HydrationPlan
import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.domain.service.HydrationPlanningEngine
import com.probablyworks.Akvo.domain.service.ReminderScheduler

class ReminderCoordinator(
    private val hydrationPlanningEngine: HydrationPlanningEngine,
    private val reminderScheduler: ReminderScheduler,
) {
    suspend fun reconcile(settings: HydrationSettings) = updateSchedule(
        settings = settings,
        schedule = reminderScheduler::replaceSchedule,
    )

    suspend fun refresh(settings: HydrationSettings) = updateSchedule(
        settings = settings,
        schedule = reminderScheduler::refreshSchedule,
    )

    private suspend fun updateSchedule(
        settings: HydrationSettings,
        schedule: suspend (HydrationPlan) -> Unit,
    ) {
        if (settings.notificationsEnabled) {
            schedule(hydrationPlanningEngine.createPlan(settings))
        } else {
            reminderScheduler.cancelAll()
        }
    }
}
