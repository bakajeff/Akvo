package com.probablyworks.Akvo.application

import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.domain.service.BalancedHydrationPlanningEngine
import com.probablyworks.Akvo.testutil.FakeReminderScheduler
import java.time.LocalTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderCoordinatorTest {
    private val scheduler = FakeReminderScheduler()
    private val coordinator = ReminderCoordinator(BalancedHydrationPlanningEngine(), scheduler)

    @Test
    fun `enabled settings replace schedule with generated plan`() = runTest {
        coordinator.reconcile(settings(enabled = true))

        val plan = scheduler.receivedSchedules.single()
        assertEquals(2400, plan.dailyGoalMl)
        assertEquals(300, plan.suggestedDoseMl)
        assertEquals(0, scheduler.cancelCalls)
    }

    @Test
    fun `disabled settings cancel without generating schedule`() = runTest {
        coordinator.reconcile(settings(enabled = false))

        assertEquals(1, scheduler.cancelCalls)
        assertEquals(emptyList<Any>(), scheduler.receivedSchedules)
    }

    @Test
    fun `modified enabled settings replace schedule with new plan`() = runTest {
        coordinator.reconcile(settings(enabled = true))
        coordinator.reconcile(settings(goalMl = 2500, enabled = true))

        assertEquals(listOf(2400, 2500), scheduler.receivedSchedules.map { it.dailyGoalMl })
    }

    private fun settings(
        goalMl: Int = 2400,
        enabled: Boolean,
    ) = HydrationSettings(
        dailyGoalMl = goalMl,
        routineStart = LocalTime.of(7, 0),
        routineEnd = LocalTime.of(23, 0),
        notificationsEnabled = enabled,
    )
}
