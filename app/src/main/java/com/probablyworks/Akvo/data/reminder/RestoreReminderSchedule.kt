package com.probablyworks.Akvo.data.reminder

import com.probablyworks.Akvo.di.AppContainer
import kotlinx.coroutines.flow.first

internal suspend fun restoreReminderSchedule(appContainer: AppContainer) {
    val settings = appContainer.settingsRepository.observeSettings().first() ?: return
    if (settings.notificationsEnabled && !appContainer.notificationPermissionChecker.isGranted()) {
        appContainer.settingsRepository.setNotificationsEnabled(false)
    } else {
        appContainer.reminderCoordinator.reconcile(settings)
    }
}

internal suspend fun refreshReminderSchedule(appContainer: AppContainer) {
    val settings = appContainer.settingsRepository.observeSettings().first() ?: return
    if (settings.notificationsEnabled && !appContainer.notificationPermissionChecker.isGranted()) {
        appContainer.settingsRepository.setNotificationsEnabled(false)
    } else {
        appContainer.reminderCoordinator.refresh(settings)
    }
}
