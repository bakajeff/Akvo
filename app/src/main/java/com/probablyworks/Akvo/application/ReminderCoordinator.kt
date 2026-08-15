package com.probablyworks.Akvo.application

import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.domain.service.HydrationPlanningEngine
import com.probablyworks.Akvo.domain.service.ReminderScheduler

class ReminderCoordinator(
    private val hydrationPlanningEngine: HydrationPlanningEngine,
    private val reminderScheduler: ReminderScheduler,
) {
    suspend fun reconcile(settings: HydrationSettings) {
        if (settings.notificationsEnabled) {
            reminderScheduler.replaceSchedule(hydrationPlanningEngine.createPlan(settings))
        } else {
            reminderScheduler.cancelAll()
        }
    }

    suspend fun refresh(settings: HydrationSettings) {
        if (settings.notificationsEnabled) {
            reminderScheduler.refreshSchedule(hydrationPlanningEngine.createPlan(settings))
        } else {
            reminderScheduler.cancelAll()
        }
    }
}
