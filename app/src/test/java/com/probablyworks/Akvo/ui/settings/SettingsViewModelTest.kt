package com.probablyworks.Akvo.ui.settings

import com.probablyworks.Akvo.application.ReminderCoordinator
import com.probablyworks.Akvo.application.ReminderCoordinatingSettingsRepository
import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.domain.repository.SettingsRepository
import com.probablyworks.Akvo.domain.service.BalancedHydrationPlanningEngine
import com.probablyworks.Akvo.testutil.FakeReminderScheduler
import com.probablyworks.Akvo.testutil.FakeSettingsRepository
import com.probablyworks.Akvo.testutil.MainDispatcherRule
import java.time.LocalTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val planner = BalancedHydrationPlanningEngine()

    @Test
    fun `persisted settings initialize draft and plan`() = runTest {
        val viewModel = viewModel(FakeSettingsRepository(settings(enabled = true)))
        assertEquals(SettingsUiState.Loading, viewModel.uiState.value)

        runCurrent()

        val state = viewModel.readyState()
        assertEquals("2400", state.dailyGoalInput)
        assertEquals(LocalTime.of(7, 0), state.routineStart)
        assertEquals(LocalTime.of(23, 0), state.routineEnd)
        assertTrue(state.notificationsEnabled)
        assertEquals(2400, state.plan?.dailyGoalMl)
        assertFalse(state.hasUnsavedChanges)
    }

    @Test
    fun `editing goal changes only draft`() = runTest {
        val repository = FakeSettingsRepository(settings(enabled = false))
        val viewModel = viewModel(repository)
        runCurrent()

        viewModel.onDailyGoalChanged("2600")

        assertEquals("2600", viewModel.readyState().dailyGoalInput)
        assertTrue(viewModel.readyState().hasUnsavedChanges)
        assertEquals(2400, repository.currentSettings().dailyGoalMl)
        assertEquals(0, repository.saveAttempts)
    }

    @Test
    fun `editing routine changes draft without persistence`() = runTest {
        val repository = FakeSettingsRepository(settings(enabled = false))
        val viewModel = viewModel(repository)
        runCurrent()

        viewModel.onRoutineStartChanged(LocalTime.of(8, 0))
        viewModel.onRoutineEndChanged(LocalTime.of(22, 0))

        val state = viewModel.readyState()
        assertEquals(LocalTime.of(8, 0), state.routineStart)
        assertEquals(LocalTime.of(22, 0), state.routineEnd)
        assertTrue(state.hasUnsavedChanges)
        assertEquals(LocalTime.of(7, 0), repository.currentSettings().routineStart)
    }

    @Test
    fun `external emission does not overwrite an active draft`() = runTest {
        val repository = FakeSettingsRepository(settings(enabled = false))
        val viewModel = viewModel(repository)
        runCurrent()
        viewModel.onDailyGoalChanged("2600")

        repository.emit(settings(goal = 3000, enabled = false))
        runCurrent()

        assertEquals("2600", viewModel.readyState().dailyGoalInput)
    }

    @Test
    fun `external emission refreshes a clean draft`() = runTest {
        val repository = FakeSettingsRepository(settings(enabled = false))
        val viewModel = viewModel(repository)
        runCurrent()

        repository.emit(settings(goal = 3000, enabled = false))
        runCurrent()

        assertEquals("3000", viewModel.readyState().dailyGoalInput)
        assertFalse(viewModel.readyState().hasUnsavedChanges)
    }

    @Test
    fun `valid changes are saved and become the new baseline`() = runTest {
        val repository = FakeSettingsRepository(settings(enabled = false))
        val viewModel = viewModel(repository)
        runCurrent()
        viewModel.onDailyGoalChanged("2600")

        viewModel.onSaveRequested(notificationPermissionGranted = false)
        runCurrent()

        assertEquals(2600, repository.savedSettings.single().dailyGoalMl)
        assertFalse(viewModel.readyState().hasUnsavedChanges)
        assertEquals(SettingsFeedback.Saved, viewModel.readyState().feedback)
    }

    @Test
    fun `saving without changes creates no side effects`() = runTest {
        val repository = FakeSettingsRepository(settings(enabled = false))
        val viewModel = viewModel(repository)
        runCurrent()

        viewModel.onSaveRequested(notificationPermissionGranted = false)
        runCurrent()

        assertEquals(0, repository.saveAttempts)
        assertEquals(SettingsFeedback.Saved, viewModel.readyState().feedback)
    }

    @Test
    fun `invalid goal is not saved`() = runTest {
        val repository = FakeSettingsRepository(settings(enabled = false))
        val viewModel = viewModel(repository)
        runCurrent()
        viewModel.onDailyGoalChanged("")

        viewModel.onSaveRequested(notificationPermissionGranted = false)

        assertEquals(SettingsValidation.InvalidDailyGoal, viewModel.readyState().validation)
        assertEquals(0, repository.saveAttempts)
        assertNull(viewModel.readyState().plan)
    }

    @Test
    fun `invalid routine is not saved`() = runTest {
        val repository = FakeSettingsRepository(settings(enabled = false))
        val viewModel = viewModel(repository)
        runCurrent()
        viewModel.onRoutineStartChanged(LocalTime.of(23, 0))

        viewModel.onSaveRequested(notificationPermissionGranted = false)

        assertEquals(SettingsValidation.InvalidRoutine, viewModel.readyState().validation)
        assertEquals(0, repository.saveAttempts)
    }

    @Test
    fun `persistence failure preserves draft for retry`() = runTest {
        val repository = FakeSettingsRepository(settings(enabled = false)).apply {
            saveError = IllegalStateException("disk")
        }
        val viewModel = viewModel(repository)
        runCurrent()
        viewModel.onDailyGoalChanged("2600")

        viewModel.onSaveRequested(notificationPermissionGranted = false)
        runCurrent()

        val state = viewModel.readyState()
        assertEquals("2600", state.dailyGoalInput)
        assertTrue(state.hasUnsavedChanges)
        assertEquals(SettingsFeedback.SaveFailed, state.feedback)
    }

    @Test
    fun `changing active settings replaces reminder schedule`() = runTest {
        val delegate = FakeSettingsRepository(settings(enabled = true))
        val scheduler = FakeReminderScheduler()
        val viewModel = viewModel(coordinatingRepository(delegate, scheduler))
        runCurrent()
        viewModel.onDailyGoalChanged("2600")

        viewModel.onSaveRequested(notificationPermissionGranted = true)
        runCurrent()

        assertEquals(2600, scheduler.receivedSchedules.single().dailyGoalMl)
    }

    @Test
    fun `changing disabled settings does not schedule or cancel reminders`() = runTest {
        val delegate = FakeSettingsRepository(settings(enabled = false))
        val scheduler = FakeReminderScheduler()
        val viewModel = viewModel(coordinatingRepository(delegate, scheduler))
        runCurrent()
        viewModel.onDailyGoalChanged("2600")

        viewModel.onSaveRequested(notificationPermissionGranted = false)
        runCurrent()

        assertTrue(scheduler.receivedSchedules.isEmpty())
        assertEquals(0, scheduler.cancelCalls)
    }

    @Test
    fun `disabling reminders saves false and cancels all schedules`() = runTest {
        val delegate = FakeSettingsRepository(settings(enabled = true))
        val scheduler = FakeReminderScheduler()
        val viewModel = viewModel(coordinatingRepository(delegate, scheduler))
        runCurrent()
        viewModel.onNotificationsEnabledChanged(false)

        viewModel.onSaveRequested(notificationPermissionGranted = false)
        runCurrent()

        assertFalse(delegate.currentSettings().notificationsEnabled)
        assertEquals(1, scheduler.cancelCalls)
    }

    @Test
    fun `enabling with permission saves true and schedules reminders`() = runTest {
        val delegate = FakeSettingsRepository(settings(enabled = false))
        val scheduler = FakeReminderScheduler()
        val viewModel = viewModel(coordinatingRepository(delegate, scheduler))
        runCurrent()
        viewModel.onNotificationsEnabledChanged(true)

        viewModel.onSaveRequested(notificationPermissionGranted = true)
        runCurrent()

        assertTrue(delegate.currentSettings().notificationsEnabled)
        assertEquals(1, scheduler.receivedSchedules.size)
    }

    @Test
    fun `enabling without permission requests permission before saving`() = runTest {
        val repository = FakeSettingsRepository(settings(enabled = false))
        val viewModel = viewModel(repository)
        runCurrent()
        viewModel.onNotificationsEnabledChanged(true)

        viewModel.onSaveRequested(notificationPermissionGranted = false)

        assertTrue(viewModel.readyState().requiresNotificationPermission)
        assertEquals(0, repository.saveAttempts)

        viewModel.onPermissionRequestStarted()
        viewModel.onNotificationPermissionResult(false)
        assertEquals(SettingsFeedback.NotificationPermissionRequired, viewModel.readyState().feedback)
        assertEquals(0, repository.saveAttempts)
    }

    @Test
    fun `scheduler failure keeps saved fields but disables reminders`() = runTest {
        val delegate = FakeSettingsRepository(settings(enabled = false))
        val scheduler = FakeReminderScheduler().apply {
            replaceError = IllegalStateException("alarm")
        }
        val viewModel = viewModel(coordinatingRepository(delegate, scheduler))
        runCurrent()
        viewModel.onDailyGoalChanged("2600")
        viewModel.onNotificationsEnabledChanged(true)

        viewModel.onSaveRequested(notificationPermissionGranted = true)
        runCurrent()

        assertEquals(2600, delegate.currentSettings().dailyGoalMl)
        assertFalse(delegate.currentSettings().notificationsEnabled)
        assertFalse(viewModel.readyState().notificationsEnabled)
        assertFalse(viewModel.readyState().hasUnsavedChanges)
        assertEquals(SettingsFeedback.RemindersUpdateFailed, viewModel.readyState().feedback)
    }

    @Test
    fun `discard restores persisted draft without writing repository`() = runTest {
        val repository = FakeSettingsRepository(settings(enabled = false))
        val viewModel = viewModel(repository)
        runCurrent()
        viewModel.onDailyGoalChanged("2600")

        assertFalse(viewModel.requestBack())
        assertTrue(viewModel.readyState().showDiscardDialog)
        viewModel.discardChanges()

        assertEquals("2400", viewModel.readyState().dailyGoalInput)
        assertFalse(viewModel.readyState().hasUnsavedChanges)
        assertEquals(0, repository.saveAttempts)
    }

    private fun viewModel(repository: SettingsRepository) = SettingsViewModel(repository, planner)

    private fun coordinatingRepository(
        delegate: FakeSettingsRepository,
        scheduler: FakeReminderScheduler,
    ) = ReminderCoordinatingSettingsRepository(
        delegate,
        ReminderCoordinator(planner, scheduler),
    )

    private fun SettingsViewModel.readyState() = uiState.value as SettingsUiState.Ready

    private fun settings(
        goal: Int = 2400,
        enabled: Boolean,
    ) = HydrationSettings(
        dailyGoalMl = goal,
        routineStart = LocalTime.of(7, 0),
        routineEnd = LocalTime.of(23, 0),
        notificationsEnabled = enabled,
    )
}
