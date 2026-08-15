package com.probablyworks.Akvo.domain.repository

import com.probablyworks.Akvo.domain.model.HydrationSettings
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    fun observeSettings(): Flow<HydrationSettings?>

    suspend fun saveSettings(settings: HydrationSettings)

    suspend fun setNotificationsEnabled(enabled: Boolean)
}
