package com.probablyworks.Akvo.ui.home

import com.probablyworks.Akvo.application.AddHydrationEntry
import com.probablyworks.Akvo.domain.model.HydrationEntry
import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.domain.service.BalancedHydrationPlanningEngine
import com.probablyworks.Akvo.domain.service.Clock
import com.probablyworks.Akvo.testutil.FakeHydrationRepository
import com.probablyworks.Akvo.testutil.FakeSettingsRepository
import com.probablyworks.Akvo.testutil.FixedIdGenerator
import com.probablyworks.Akvo.testutil.FixedTimeZoneProvider
import com.probablyworks.Akvo.testutil.MainDispatcherRule
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val zone = ZoneId.of("America/Fortaleza")
    private val id = UUID.fromString("00000000-0000-0000-0000-000000000123")

    @Test
    fun `state starts loading`() = runTest {
        val viewModel = createViewModel(FakeSettingsRepository(validSettings()))

        assertEquals(HomeUiState.Loading, viewModel.uiState.value)
    }

    @Test
    fun `day without entries has zero progress and the full goal remaining`() = runTest {
        val viewModel = createViewModel(FakeSettingsRepository(validSettings()))
        runCurrent()

        val state = viewModel.uiState.value as HomeUiState.Ready
        assertEquals(0L, state.consumedTodayMl)
        assertEquals(2400L, state.remainingMl)
        assertEquals(0f, state.progress)
        assertEquals(emptyList<HydrationEntry>(), state.entries)
    }

    @Test
    fun `existing entries are summed`() = runTest {
        val repository = FakeHydrationRepository(
            listOf(
                entry(300, "2026-08-15T10:00:00Z", 1),
                entry(300, "2026-08-15T11:00:00Z", 2),
                entry(500, "2026-08-15T12:00:00Z", 3),
            ),
        )
        val viewModel = createViewModel(FakeSettingsRepository(validSettings()), repository)
        runCurrent()

        assertEquals(1100L, (viewModel.uiState.value as HomeUiState.Ready).consumedTodayMl)
    }

    @Test
    fun `today entries produce real progress and remaining amount`() = runTest {
        val repository = FakeHydrationRepository(
            listOf(
                entry(300, "2026-08-15T10:00:00Z", 1),
                entry(500, "2026-08-15T20:00:00Z", 2),
                entry(900, "2026-08-16T04:00:00Z", 3),
            ),
        )
        val viewModel = createViewModel(FakeSettingsRepository(validSettings()), repository)
        runCurrent()

        val state = viewModel.uiState.value as HomeUiState.Ready
        assertEquals(LocalDate.of(2026, 8, 15), state.date)
        assertEquals(800L, state.consumedTodayMl)
        assertEquals(1600L, state.remainingMl)
        assertEquals(1f / 3f, state.progress, 0.0001f)
        assertEquals(listOf(150, 300, 500), state.quickAmountsMl)
        assertEquals(2, state.entries.size)
    }

    @Test
    fun `progress can exceed goal while visual progress is capped`() = runTest {
        val repository = FakeHydrationRepository(listOf(entry(2600, "2026-08-15T12:00:00Z", 1)))
        val viewModel = createViewModel(FakeSettingsRepository(validSettings()), repository)
        runCurrent()

        val state = viewModel.uiState.value as HomeUiState.Ready
        assertEquals(2600L, state.consumedTodayMl)
        assertEquals(0L, state.remainingMl)
        assertTrue(state.progress > 1f)
        assertEquals(1f, state.visualProgress)
    }

    @Test
    fun `quick add persists and reactively updates progress`() = runTest {
        val repository = FakeHydrationRepository()
        val viewModel = createViewModel(FakeSettingsRepository(validSettings()), repository)
        runCurrent()

        viewModel.addWater(150)
        runCurrent()

        assertEquals(150, repository.addedEntries.single().amountMl)
        val state = viewModel.uiState.value as HomeUiState.Ready
        assertEquals(150L, state.consumedTodayMl)
        assertFalse(state.isAdding)
        assertFalse(state.addError)
    }

    @Test
    fun `in flight add reports loading without blocking another add`() = runTest {
        val repository = FakeHydrationRepository().apply { addGate = CompletableDeferred() }
        val viewModel = createViewModel(FakeSettingsRepository(validSettings()), repository)
        runCurrent()

        viewModel.addWater(150)
        viewModel.addWater(500)
        runCurrent()
        assertTrue((viewModel.uiState.value as HomeUiState.Ready).isAdding)

        repository.addGate?.complete(Unit)
        runCurrent()
        val state = viewModel.uiState.value as HomeUiState.Ready
        assertEquals(listOf(150, 500), repository.addedEntries.map { it.amountMl })
        assertEquals(650L, state.consumedTodayMl)
        assertFalse(state.isAdding)
    }

    @Test
    fun `repository failure is represented and can be dismissed`() = runTest {
        val repository = FakeHydrationRepository(
            listOf(entry(500, "2026-08-15T12:00:00Z", 1)),
        ).apply { addError = IllegalStateException("disk") }
        val viewModel = createViewModel(FakeSettingsRepository(validSettings()), repository)
        runCurrent()

        viewModel.addWater(300)
        runCurrent()
        val failedState = viewModel.uiState.value as HomeUiState.Ready
        assertTrue(failedState.addError)
        assertEquals(500L, failedState.consumedTodayMl)

        viewModel.dismissAddError()
        runCurrent()
        assertFalse((viewModel.uiState.value as HomeUiState.Ready).addError)
    }

    @Test
    fun `cancelled add is not presented as a repository failure`() = runTest {
        val repository = FakeHydrationRepository().apply {
            addError = CancellationException("cancelled")
        }
        val viewModel = createViewModel(FakeSettingsRepository(validSettings()), repository)
        runCurrent()

        viewModel.addWater(300)
        runCurrent()

        val state = viewModel.uiState.value as HomeUiState.Ready
        assertFalse(state.addError)
        assertFalse(state.isAdding)
    }

    @Test
    fun `resume refresh changes observation to the new local day`() = runTest {
        val clock = MutableClock(Instant.parse("2026-08-16T02:59:59Z"))
        val repository = FakeHydrationRepository(
            listOf(
                entry(150, "2026-08-16T02:59:59Z", 1),
                entry(500, "2026-08-16T03:00:00Z", 2),
            ),
        )
        val viewModel = createViewModel(FakeSettingsRepository(validSettings()), repository, clock)
        runCurrent()
        assertEquals(150L, (viewModel.uiState.value as HomeUiState.Ready).consumedTodayMl)

        clock.instant = Instant.parse("2026-08-16T03:00:00Z")
        viewModel.refreshCurrentDay()
        runCurrent()

        val state = viewModel.uiState.value as HomeUiState.Ready
        assertEquals(LocalDate.of(2026, 8, 16), state.date)
        assertEquals(500L, state.consumedTodayMl)
    }

    @Test
    fun `repository emissions update progress without a manual increment`() = runTest {
        val repository = FakeHydrationRepository()
        val viewModel = createViewModel(FakeSettingsRepository(validSettings()), repository)
        runCurrent()

        repository.emit(listOf(entry(500, "2026-08-15T12:00:00Z", 1)))
        runCurrent()

        val state = viewModel.uiState.value as HomeUiState.Ready
        assertEquals(500L, state.consumedTodayMl)
        assertEquals(1900L, state.remainingMl)
    }

    @Test
    fun `updated settings refresh goal and suggested quick amount`() = runTest {
        val settingsRepository = FakeSettingsRepository(validSettings())
        val hydrationRepository = FakeHydrationRepository(
            listOf(entry(500, "2026-08-15T12:00:00Z", 1)),
        )
        val viewModel = createViewModel(settingsRepository, hydrationRepository)
        runCurrent()

        settingsRepository.emit(
            HydrationSettings(2500, LocalTime.of(7, 30), LocalTime.of(22, 30)),
        )
        runCurrent()

        val state = viewModel.uiState.value as HomeUiState.Ready
        assertEquals(2500, state.settings.dailyGoalMl)
        assertEquals(0.2f, state.progress, 0.0001f)
        assertTrue(state.quickAmountsMl.contains(state.plan.suggestedDoseMl))
    }

    @Test
    fun `granted permission allows enabling reminders`() = runTest {
        val settingsRepository = FakeSettingsRepository(validSettings())
        val viewModel = createViewModel(settingsRepository)
        runCurrent()

        viewModel.onNotificationPermissionChecked(true)
        viewModel.setRemindersEnabled(true)
        runCurrent()

        assertEquals(listOf(true), settingsRepository.notificationUpdates)
        val state = viewModel.uiState.value as HomeUiState.Ready
        assertTrue(state.settings.notificationsEnabled)
        assertTrue(state.notificationPermissionGranted)
        assertFalse(state.isUpdatingReminders)
    }

    @Test
    fun `denied permission leaves reminders disabled`() = runTest {
        val settingsRepository = FakeSettingsRepository(validSettings())
        val viewModel = createViewModel(settingsRepository)
        runCurrent()

        viewModel.onNotificationPermissionResult(false)
        runCurrent()

        assertEquals(emptyList<Boolean>(), settingsRepository.notificationUpdates)
        val state = viewModel.uiState.value as HomeUiState.Ready
        assertFalse(state.settings.notificationsEnabled)
        assertEquals(ReminderUiError.PermissionRequired, state.reminderError)
    }

    @Test
    fun `disabling reminders persists false`() = runTest {
        val settingsRepository = FakeSettingsRepository(
            validSettings().copy(notificationsEnabled = true),
        )
        val viewModel = createViewModel(settingsRepository)
        runCurrent()

        viewModel.onNotificationPermissionChecked(true)
        viewModel.setRemindersEnabled(false)
        runCurrent()

        assertEquals(listOf(false), settingsRepository.notificationUpdates)
        assertFalse((viewModel.uiState.value as HomeUiState.Ready).settings.notificationsEnabled)
    }

    @Test
    fun `notification update failure does not crash and reports error`() = runTest {
        val settingsRepository = FakeSettingsRepository(validSettings()).apply {
            notificationUpdateError = IllegalStateException("scheduler")
        }
        val viewModel = createViewModel(settingsRepository)
        runCurrent()

        viewModel.onNotificationPermissionChecked(true)
        viewModel.setRemindersEnabled(true)
        runCurrent()

        val state = viewModel.uiState.value as HomeUiState.Ready
        assertFalse(state.settings.notificationsEnabled)
        assertEquals(ReminderUiError.UpdateFailed, state.reminderError)
        assertFalse(state.isUpdatingReminders)
    }

    @Test
    fun `cancelled reminder update is not presented as a scheduling failure`() = runTest {
        val settingsRepository = FakeSettingsRepository(validSettings()).apply {
            notificationUpdateError = CancellationException("cancelled")
        }
        val viewModel = createViewModel(settingsRepository)
        runCurrent()

        viewModel.onNotificationPermissionChecked(true)
        viewModel.setRemindersEnabled(true)
        runCurrent()

        val state = viewModel.uiState.value as HomeUiState.Ready
        assertEquals(null, state.reminderError)
        assertFalse(state.isUpdatingReminders)
    }

    @Test
    fun `revoked system permission disables an active preference`() = runTest {
        val settingsRepository = FakeSettingsRepository(
            validSettings().copy(notificationsEnabled = true),
        )
        val viewModel = createViewModel(settingsRepository)
        runCurrent()

        viewModel.onNotificationPermissionChecked(false)
        runCurrent()

        assertEquals(listOf(false), settingsRepository.notificationUpdates)
        assertFalse((viewModel.uiState.value as HomeUiState.Ready).settings.notificationsEnabled)
    }

    private fun createViewModel(
        settingsRepository: FakeSettingsRepository,
        hydrationRepository: FakeHydrationRepository = FakeHydrationRepository(),
        clock: Clock = MutableClock(Instant.parse("2026-08-15T12:00:00Z")),
    ): HomeViewModel {
        val planningEngine = BalancedHydrationPlanningEngine()
        return HomeViewModel(
            settingsRepository = settingsRepository,
            hydrationRepository = hydrationRepository,
            hydrationPlanningEngine = planningEngine,
            addHydrationEntry = AddHydrationEntry(
                hydrationRepository,
                clock,
                FixedIdGenerator(id),
            ),
            clock = clock,
            timeZoneProvider = FixedTimeZoneProvider(zone),
        )
    }

    private fun validSettings() = HydrationSettings(
        dailyGoalMl = 2400,
        routineStart = LocalTime.of(7, 0),
        routineEnd = LocalTime.of(23, 0),
    )

    private fun entry(amount: Int, instant: String, id: Long) = HydrationEntry(
        UUID(0, id), amount, Instant.parse(instant),
    )

    private class MutableClock(var instant: Instant) : Clock {
        override fun now(): Instant = instant
    }
}
