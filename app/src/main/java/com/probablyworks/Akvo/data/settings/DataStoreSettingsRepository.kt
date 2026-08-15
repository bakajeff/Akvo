package com.probablyworks.Akvo.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.domain.repository.SettingsRepository
import com.probablyworks.Akvo.domain.service.HydrationPlanningEngine
import com.probablyworks.Akvo.domain.service.InvalidHydrationSettingsException
import java.io.IOException
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class DataStoreSettingsRepository(
    private val dataStore: DataStore<Preferences>,
    private val hydrationPlanningEngine: HydrationPlanningEngine,
) : SettingsRepository {
    override fun observeSettings(): Flow<HydrationSettings?> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map(::toSettingsOrNull)
        .distinctUntilChanged()

    override suspend fun saveSettings(settings: HydrationSettings) {
        hydrationPlanningEngine.createPlan(settings)
        dataStore.edit { preferences ->
            preferences[DailyGoalMlKey] = settings.dailyGoalMl
            preferences[RoutineStartMinutesKey] = settings.routineStart.toMinutesSinceMidnight()
            preferences[RoutineEndMinutesKey] = settings.routineEnd.toMinutesSinceMidnight()
            preferences[NotificationsEnabledKey] = settings.notificationsEnabled
        }
    }

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[NotificationsEnabledKey] = enabled
        }
    }

    private fun toSettingsOrNull(preferences: Preferences): HydrationSettings? {
        val dailyGoalMl = preferences[DailyGoalMlKey] ?: return null
        val startMinutes = preferences[RoutineStartMinutesKey] ?: return null
        val endMinutes = preferences[RoutineEndMinutesKey] ?: return null
        if (startMinutes !in MinutesInDay || endMinutes !in MinutesInDay) return null

        val settings = HydrationSettings(
            dailyGoalMl = dailyGoalMl,
            routineStart = LocalTime.ofSecondOfDay(startMinutes * SecondsPerMinute),
            routineEnd = LocalTime.ofSecondOfDay(endMinutes * SecondsPerMinute),
            notificationsEnabled = preferences[NotificationsEnabledKey] ?: false,
        )
        return try {
            hydrationPlanningEngine.createPlan(settings)
            settings
        } catch (_: InvalidHydrationSettingsException) {
            null
        }
    }

    private fun LocalTime.toMinutesSinceMidnight(): Int = hour * 60 + minute

    private companion object {
        val DailyGoalMlKey = intPreferencesKey("daily_goal_ml")
        val RoutineStartMinutesKey = intPreferencesKey("routine_start_minutes")
        val RoutineEndMinutesKey = intPreferencesKey("routine_end_minutes")
        val NotificationsEnabledKey = booleanPreferencesKey("notifications_enabled")
        val MinutesInDay = 0 until 24 * 60
        const val SecondsPerMinute = 60L
    }
}

internal fun createSettingsDataStore(context: Context): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { context.preferencesDataStoreFile("hydration_settings") },
    )
