package com.probablyworks.Akvo.application

import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class ReminderCoordinatingSettingsRepository(
    private val delegate: SettingsRepository,
    private val reminderCoordinator: ReminderCoordinator,
) : SettingsRepository {
    override fun observeSettings(): Flow<HydrationSettings?> = delegate.observeSettings()

    override suspend fun saveSettings(settings: HydrationSettings) {
        delegate.saveSettings(settings)
        try {
            reminderCoordinator.reconcile(settings)
        } catch (exception: Exception) {
            rollbackEnabledState(settings)
            throw exception
        }
    }

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        val current = delegate.observeSettings().first()
            ?: error("Hydration settings are not available")
        val updated = current.copy(notificationsEnabled = enabled)
        delegate.setNotificationsEnabled(enabled)
        try {
            reminderCoordinator.reconcile(updated)
        } catch (exception: Exception) {
            rollbackEnabledState(updated)
            throw exception
        }
    }

    private suspend fun rollbackEnabledState(settings: HydrationSettings) {
        if (!settings.notificationsEnabled) return
        delegate.setNotificationsEnabled(false)
        runCatching {
            reminderCoordinator.reconcile(settings.copy(notificationsEnabled = false))
        }
    }
}
