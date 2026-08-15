package com.probablyworks.Akvo.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.domain.service.BalancedHydrationPlanningEngine
import java.io.File
import java.time.LocalTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class DataStoreSettingsRepositoryTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `empty DataStore emits no settings`() = runTest {
        val repository = createRepository(createDataStore())

        assertNull(repository.observeSettings().first())
    }

    @Test
    fun `saved settings can be loaded unchanged`() = runTest {
        val dataStore = createDataStore()
        val repository = createRepository(dataStore)
        val settings = settings()

        repository.saveSettings(settings)

        assertEquals(settings, createRepository(dataStore).observeSettings().filterNotNull().first())
    }

    @Test
    fun `legacy settings without notification preference default to disabled`() = runTest {
        val dataStore = createDataStore()
        dataStore.edit { preferences ->
            preferences[DailyGoalKey] = 2400
            preferences[RoutineStartKey] = 7 * 60
            preferences[RoutineEndKey] = 23 * 60
        }

        val loaded = createRepository(dataStore).observeSettings().filterNotNull().first()

        assertEquals(false, loaded.notificationsEnabled)
    }

    @Test
    fun `enabled notification preference survives round trip`() = runTest {
        val repository = createRepository(createDataStore())

        repository.saveSettings(settings(notificationsEnabled = true))

        assertEquals(
            true,
            repository.observeSettings().filterNotNull().first().notificationsEnabled,
        )
    }

    @Test
    fun `updating only notifications preserves goal and routine`() = runTest {
        val repository = createRepository(createDataStore())
        val original = settings()
        repository.saveSettings(original)

        repository.setNotificationsEnabled(true)

        assertEquals(
            original.copy(notificationsEnabled = true),
            repository.observeSettings().filterNotNull().first(),
        )
    }

    @Test
    fun `notifications can be disabled without changing other settings`() = runTest {
        val repository = createRepository(createDataStore())
        val original = settings(notificationsEnabled = true)
        repository.saveSettings(original)

        repository.setNotificationsEnabled(false)

        assertEquals(
            original.copy(notificationsEnabled = false),
            repository.observeSettings().filterNotNull().first(),
        )
    }

    @Test
    fun `saving replacement settings emits updated value`() = runTest {
        val repository = createRepository(createDataStore())
        val first = settings()
        val second = settings(goalMl = 2500, start = LocalTime.of(6, 30), end = LocalTime.of(22, 0))

        repository.saveSettings(first)
        assertEquals(first, repository.observeSettings().filterNotNull().first())

        repository.saveSettings(second)
        assertEquals(second, repository.observeSettings().filterNotNull().first())
    }

    @Test
    fun `minutes since midnight preserve non-whole-hour times`() = runTest {
        val repository = createRepository(createDataStore())
        val settings = settings(start = LocalTime.of(7, 30), end = LocalTime.of(23, 45))

        repository.saveSettings(settings)

        assertEquals(settings, repository.observeSettings().filterNotNull().first())
    }

    @Test
    fun `incomplete preferences emit no settings`() = runTest {
        val dataStore = createDataStore()
        dataStore.edit { preferences ->
            preferences[DailyGoalKey] = 2400
            preferences[RoutineStartKey] = 7 * 60
        }

        assertNull(createRepository(dataStore).observeSettings().first())
    }

    @Test
    fun `invalid preferences recover as missing settings`() = runTest {
        val invalidValues = listOf(
            Triple(0, 7 * 60, 23 * 60),
            Triple(2400, 23 * 60, 7 * 60),
            Triple(2400, -1, 23 * 60),
            Triple(2400, 7 * 60, 24 * 60),
        )

        invalidValues.forEachIndexed { index, (goal, start, end) ->
            val dataStore = createDataStore("invalid_$index.preferences_pb")
            dataStore.edit { preferences ->
                preferences[DailyGoalKey] = goal
                preferences[RoutineStartKey] = start
                preferences[RoutineEndKey] = end
            }

            assertNull(createRepository(dataStore).observeSettings().first())
        }
    }

    private fun TestScope.createDataStore(
        fileName: String = "settings.preferences_pb",
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        scope = backgroundScope,
        produceFile = { File(temporaryFolder.root, fileName) },
    )

    private fun createRepository(dataStore: DataStore<Preferences>) =
        DataStoreSettingsRepository(dataStore, BalancedHydrationPlanningEngine())

    private fun settings(
        goalMl: Int = 2400,
        start: LocalTime = LocalTime.of(7, 0),
        end: LocalTime = LocalTime.of(23, 0),
        notificationsEnabled: Boolean = false,
    ) = HydrationSettings(goalMl, start, end, notificationsEnabled)

    private companion object {
        val DailyGoalKey = intPreferencesKey("daily_goal_ml")
        val RoutineStartKey = intPreferencesKey("routine_start_minutes")
        val RoutineEndKey = intPreferencesKey("routine_end_minutes")
    }
}
