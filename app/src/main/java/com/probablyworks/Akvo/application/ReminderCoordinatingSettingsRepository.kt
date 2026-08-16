package com.probablyworks.Akvo.application

import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.domain.repository.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class ReminderCoordinatingSettingsRepository(
    private val delegate: SettingsRepository,
    private val reminderCoordinator: ReminderCoordinator,
) : SettingsRepository {
    override fun observeSettings(): Flow<HydrationSettings?> = delegate.observeSettings()

    override suspend fun saveSettings(settings: HydrationSettings) {
        val previous = delegate.observeSettings().first()
        if (previous == settings) return
        delegate.saveSettings(settings)
        if (!requiresReconciliation(previous, settings)) return
        try {
            reminderCoordinator.reconcile(settings)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            rollbackEnabledState(settings)
            throw ReminderSchedulingException(exception)
        }
    }

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        val current = delegate.observeSettings().first()
            ?: error("Hydration settings are not available")
        if (current.notificationsEnabled == enabled) return
        val updated = current.copy(notificationsEnabled = enabled)
        delegate.setNotificationsEnabled(enabled)
        try {
            reminderCoordinator.reconcile(updated)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            rollbackEnabledState(updated)
            throw ReminderSchedulingException(exception)
        }
    }

    private fun requiresReconciliation(
        previous: HydrationSettings?,
        updated: HydrationSettings,
    ): Boolean = when {
        updated.notificationsEnabled -> previous != updated
        previous?.notificationsEnabled == true -> true
        else -> false
    }

    private suspend fun rollbackEnabledState(settings: HydrationSettings) {
        if (!settings.notificationsEnabled) return
        delegate.setNotificationsEnabled(false)
        runCatching {
            reminderCoordinator.reconcile(settings.copy(notificationsEnabled = false))
        }
    }
}

class ReminderSchedulingException(cause: Throwable) : Exception(cause)
