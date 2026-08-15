package com.probablyworks.Akvo.application

import com.probablyworks.Akvo.domain.service.Clock
import com.probablyworks.Akvo.testutil.FakeReminderScheduler
import com.probablyworks.Akvo.testutil.FakeSettingsRepository
import com.probablyworks.Akvo.domain.model.HydrationSettings
import java.time.Instant
import java.time.LocalTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SnoozeHydrationReminderTest {
    @Test
    fun `snooze schedules same amount fifteen minutes from now`() = runTest {
        val scheduler = FakeReminderScheduler()
        val action = action(scheduler, MutableClock(Instant.parse("2026-08-15T17:00:00Z")))

        assertTrue(action("R1", 300))

        val oneOff = scheduler.oneOffReminders.single()
        assertEquals("R1:snooze", oneOff.reminderId)
        assertEquals(300, oneOff.amountMl)
        assertEquals(Instant.parse("2026-08-15T17:15:00Z"), oneOff.triggerAt)
    }

    @Test
    fun `invalid snooze does not schedule`() = runTest {
        val scheduler = FakeReminderScheduler()
        val action = action(scheduler, MutableClock(Instant.parse("2026-08-15T17:00:00Z")))

        assertFalse(action("", 300))
        assertFalse(action("R1", 0))
        assertEquals(emptyList<Any>(), scheduler.oneOffReminders)
    }

    @Test
    fun `same snooze action is idempotent`() = runTest {
        val scheduler = FakeReminderScheduler()
        val action = action(scheduler, MutableClock(Instant.parse("2026-08-15T17:00:00Z")))

        action("R1", 300)
        action("R1", 300)

        assertEquals(1, scheduler.oneOffReminders.size)
    }

    @Test
    fun `a snoozed notification can be snoozed again deterministically`() = runTest {
        val scheduler = FakeReminderScheduler()
        val clock = MutableClock(Instant.parse("2026-08-15T17:00:00Z"))
        val action = action(scheduler, clock)

        action("R1", 300)
        clock.instant = Instant.parse("2026-08-15T17:15:00Z")
        action("R1:snooze", 300)

        assertEquals(
            listOf(
                "R1:snooze" to Instant.parse("2026-08-15T17:15:00Z"),
                "R1:snooze:snooze" to Instant.parse("2026-08-15T17:30:00Z"),
            ),
            scheduler.oneOffReminders.map { it.reminderId to it.triggerAt },
        )
    }

    @Test
    fun `disabled reminders reject a stale notification snooze`() = runTest {
        val scheduler = FakeReminderScheduler()
        val action = SnoozeHydrationReminder(
            scheduler,
            MutableClock(Instant.parse("2026-08-15T17:00:00Z")),
            FakeSettingsRepository(settings(enabled = false)),
        )

        assertFalse(action("R1", 300))
        assertEquals(emptyList<Any>(), scheduler.oneOffReminders)
    }

    private fun action(scheduler: FakeReminderScheduler, clock: Clock) = SnoozeHydrationReminder(
        scheduler,
        clock,
        FakeSettingsRepository(settings(enabled = true)),
    )

    private fun settings(enabled: Boolean) = HydrationSettings(
        2400,
        LocalTime.of(7, 0),
        LocalTime.of(23, 0),
        notificationsEnabled = enabled,
    )

    private class MutableClock(var instant: Instant) : Clock {
        override fun now(): Instant = instant
    }
}
