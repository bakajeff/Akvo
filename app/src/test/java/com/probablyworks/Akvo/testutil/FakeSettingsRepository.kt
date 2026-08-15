package com.probablyworks.Akvo.testutil

import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.domain.repository.SettingsRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSettingsRepository(
    initialSettings: HydrationSettings? = null,
) : SettingsRepository {
    private val settings = MutableStateFlow(initialSettings)

    var saveError: Throwable? = null
    var saveGate: CompletableDeferred<Unit>? = null
    val savedSettings = mutableListOf<HydrationSettings>()
    var saveAttempts: Int = 0
        private set
    var notificationUpdateError: Throwable? = null
    val notificationUpdates = mutableListOf<Boolean>()

    override fun observeSettings(): Flow<HydrationSettings?> = settings

    override suspend fun saveSettings(settings: HydrationSettings) {
        saveAttempts += 1
        saveGate?.await()
        saveError?.let { throw it }
        savedSettings += settings
        this.settings.value = settings
    }

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        notificationUpdateError?.let { throw it }
        notificationUpdates += enabled
        settings.value = settings.value?.copy(notificationsEnabled = enabled)
    }

    fun emit(settings: HydrationSettings?) {
        this.settings.value = settings
    }

    fun currentSettings(): HydrationSettings = checkNotNull(settings.value)
}
