package com.probablyworks.Akvo.application

import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.domain.service.BalancedHydrationPlanningEngine
import com.probablyworks.Akvo.testutil.FakeReminderScheduler
import com.probablyworks.Akvo.testutil.FakeSettingsRepository
import java.time.LocalTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class ReminderCoordinatingSettingsRepositoryTest {
    @Test
    fun `saving enabled plan replaces existing schedule`() = runTest {
        val delegate = FakeSettingsRepository(settings(enabled = true))
        val scheduler = FakeReminderScheduler()
        val repository = repository(delegate, scheduler)

        repository.saveSettings(settings(goalMl = 2500, enabled = true))

        assertEquals(2500, scheduler.receivedSchedules.single().dailyGoalMl)
    }

    @Test
    fun `enabling schedules reminders after preference update`() = runTest {
        val delegate = FakeSettingsRepository(settings(enabled = false))
        val scheduler = FakeReminderScheduler()
        val repository = repository(delegate, scheduler)

        repository.setNotificationsEnabled(true)

        assertEquals(listOf(true), delegate.notificationUpdates)
        assertEquals(1, scheduler.receivedSchedules.size)
    }

    @Test
    fun `scheduler failure rolls enabled preference back to false`() {
        val delegate = FakeSettingsRepository(settings(enabled = false))
        val scheduler = FakeReminderScheduler().apply {
            replaceError = IllegalStateException("alarm")
        }
        val repository = repository(delegate, scheduler)

        assertThrows(ReminderSchedulingException::class.java) {
            kotlinx.coroutines.runBlocking { repository.setNotificationsEnabled(true) }
        }

        assertEquals(listOf(true, false), delegate.notificationUpdates)
        assertFalse(delegate.currentSettings().notificationsEnabled)
        assertEquals(1, scheduler.cancelCalls)
    }

    @Test
    fun `failed cancellation remains fail closed and retries cleanup`() {
        val delegate = FakeSettingsRepository(settings(enabled = true))
        val scheduler = FakeReminderScheduler().apply {
            cancelError = IllegalStateException("alarm")
        }
        val repository = repository(delegate, scheduler)

        assertThrows(ReminderSchedulingException::class.java) {
            kotlinx.coroutines.runBlocking { repository.setNotificationsEnabled(false) }
        }

        assertFalse(delegate.currentSettings().notificationsEnabled)
        assertEquals(2, scheduler.cancelCalls)
    }

    @Test
    fun `saving changed disabled settings does not touch scheduler`() = runTest {
        val delegate = FakeSettingsRepository(settings(enabled = false))
        val scheduler = FakeReminderScheduler()
        val repository = repository(delegate, scheduler)

        repository.saveSettings(settings(goalMl = 2600, enabled = false))

        assertEquals(2600, delegate.currentSettings().dailyGoalMl)
        assertEquals(0, scheduler.cancelCalls)
        assertEquals(emptyList<Any>(), scheduler.receivedSchedules)
    }

    @Test
    fun `saving identical settings has no persistence or scheduler side effects`() = runTest {
        val current = settings(enabled = true)
        val delegate = FakeSettingsRepository(current)
        val scheduler = FakeReminderScheduler()
        val repository = repository(delegate, scheduler)

        repository.saveSettings(current)

        assertEquals(0, delegate.saveAttempts)
        assertEquals(0, scheduler.cancelCalls)
        assertEquals(emptyList<Any>(), scheduler.receivedSchedules)
    }

    private fun repository(
        delegate: FakeSettingsRepository,
        scheduler: FakeReminderScheduler,
    ) = ReminderCoordinatingSettingsRepository(
        delegate,
        ReminderCoordinator(BalancedHydrationPlanningEngine(), scheduler),
    )

    private fun settings(
        goalMl: Int = 2400,
        enabled: Boolean,
    ) = HydrationSettings(
        goalMl,
        LocalTime.of(7, 0),
        LocalTime.of(23, 0),
        notificationsEnabled = enabled,
    )
}
