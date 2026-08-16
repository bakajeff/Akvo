package com.probablyworks.Akvo.data.reminder

import com.probablyworks.Akvo.di.AppContainer
import com.probablyworks.Akvo.domain.model.HydrationSettings
import kotlinx.coroutines.flow.first

internal suspend fun restoreReminderSchedule(appContainer: AppContainer) {
    updateReminderSchedule(appContainer, appContainer.reminderCoordinator::reconcile)
}

internal suspend fun refreshReminderSchedule(appContainer: AppContainer) {
    updateReminderSchedule(appContainer, appContainer.reminderCoordinator::refresh)
}

private suspend fun updateReminderSchedule(
    appContainer: AppContainer,
    update: suspend (HydrationSettings) -> Unit,
) {
    val settings = appContainer.settingsRepository.observeSettings().first() ?: return
    if (settings.notificationsEnabled && !appContainer.notificationPermissionChecker.isGranted()) {
        appContainer.settingsRepository.setNotificationsEnabled(false)
    } else {
        update(settings)
    }
}
