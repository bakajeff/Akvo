package com.probablyworks.Akvo.domain.service

import com.probablyworks.Akvo.domain.model.HydrationPlan
import com.probablyworks.Akvo.domain.model.HydrationSettings
import java.time.Duration
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BalancedHydrationPlanningEngineTest {
    private val engine = BalancedHydrationPlanningEngine()

    @Test
    fun `convenient daily goal produces eight evenly spaced 300 ml doses`() {
        val settings = settings(goalMl = 2400, start = "07:00", end = "23:00")

        val plan = engine.createPlan(settings)

        assertEquals(8, plan.doseCount)
        assertEquals(300, plan.suggestedDoseMl)
        assertEquals(Duration.ofHours(2), plan.interval)
        assertEquals(List(8) { 300 }, plan.reminders.map { it.amountMl })
        assertEquals(
            listOf("07:00", "09:00", "11:00", "13:00", "15:00", "17:00", "19:00", "21:00")
                .map(LocalTime::parse),
            plan.reminders.map { it.time },
        )
    }

    @Test
    fun `dose amounts preserve several daily goals exactly`() {
        listOf(2000, 2250, 2500, 2750, 3333).forEach { goalMl ->
            val plan = engine.createPlan(settings(goalMl = goalMl))

            assertEquals(goalMl, plan.reminders.sumOf { it.amountMl })
        }
    }

    @Test
    fun `uneven goal is distributed with convenient balanced amounts`() {
        val plan = engine.createPlan(settings(goalMl = 2750))

        assertEquals(8, plan.doseCount)
        assertEquals(350, plan.suggestedDoseMl)
        assertEquals(
            listOf(300, 350, 350, 350, 350, 350, 350, 350),
            plan.reminders.map { it.amountMl },
        )
    }

    @Test
    fun `reminders are ordered unique inside the routine and match the interval`() {
        val settings = settings(goalMl = 3333, start = "06:15", end = "22:45")
        val plan = engine.createPlan(settings)
        val times = plan.reminders.map { it.time }

        assertEquals(times.sorted(), times)
        assertEquals(times.size, times.distinct().size)
        assertTrue(times.all { it >= settings.routineStart && it <= settings.routineEnd })
        times.zipWithNext().forEach { (first, second) ->
            assertEquals(plan.interval, Duration.between(first, second))
        }
    }

    @Test
    fun `all doses are positive and count matches reminders`() {
        val plan = engine.createPlan(settings(goalMl = 3333))

        assertEquals(plan.doseCount, plan.reminders.size)
        assertTrue(plan.reminders.all { it.amountMl > 0 })
    }

    @Test
    fun `zero and negative goals are rejected`() {
        listOf(0, -1, -2000).forEach { goalMl ->
            assertThrows(InvalidHydrationSettingsException::class.java) {
                engine.createPlan(settings(goalMl = goalMl))
            }
        }
    }

    @Test
    fun `goal must support four positive whole milliliter doses`() {
        listOf(1, 2, 3).forEach { goalMl ->
            assertThrows(InvalidHydrationSettingsException::class.java) {
                engine.createPlan(settings(goalMl = goalMl))
            }
        }
    }

    @Test
    fun `equal and reversed routine boundaries are rejected`() {
        listOf(
            settings(start = "07:00", end = "07:00"),
            settings(start = "23:00", end = "07:00"),
        ).forEach { invalidSettings ->
            assertThrows(InvalidHydrationSettingsException::class.java) {
                engine.createPlan(invalidSettings)
            }
        }
    }

    @Test
    fun `routine must support four distinct reminder times`() {
        val settings = HydrationSettings(
            dailyGoalMl = 2400,
            routineStart = LocalTime.NOON,
            routineEnd = LocalTime.NOON.plusNanos(3),
        )

        assertThrows(InvalidHydrationSettingsException::class.java) {
            engine.createPlan(settings)
        }
    }

    @Test
    fun `same settings always produce the same plan`() {
        val settings = settings(goalMl = 3333, start = "06:15", end = "22:45")
        val firstPlan = engine.createPlan(settings)

        repeat(20) {
            assertEquals(firstPlan, engine.createPlan(settings))
        }
    }

    @Test
    fun `short routine produces distinct valid reminders`() {
        val settings = settings(goalMl = 1200, start = "12:00", end = "12:10")

        assertPlanInvariants(settings, engine.createPlan(settings))
    }

    @Test
    fun `long routine remains within boundaries`() {
        val settings = settings(goalMl = 2400, start = "00:00", end = "23:59")

        assertPlanInvariants(settings, engine.createPlan(settings))
    }

    @Test
    fun `planner maintains invariants across goals and routine windows`() {
        val goalsMl = listOf(4, 49, 50, 199, 2000, 2250, 2500, 2750, 3333, Int.MAX_VALUE)
        val windows = listOf(
            "07:00" to "07:05",
            "07:00" to "12:00",
            "07:00" to "23:00",
            "00:00" to "23:59",
        )

        goalsMl.forEach { goalMl ->
            windows.forEach { (start, end) ->
                val settings = settings(goalMl = goalMl, start = start, end = end)
                assertPlanInvariants(settings, engine.createPlan(settings))
            }
        }
    }

    private fun assertPlanInvariants(settings: HydrationSettings, plan: HydrationPlan) {
        val times = plan.reminders.map { it.time }

        assertEquals(settings.dailyGoalMl, plan.dailyGoalMl)
        assertEquals(settings.dailyGoalMl.toLong(), plan.reminders.sumOf { it.amountMl.toLong() })
        assertTrue(plan.doseCount in 4..12)
        assertTrue(plan.reminders.all { it.amountMl > 0 })
        assertTrue(times.all { it >= settings.routineStart && it <= settings.routineEnd })
        assertEquals(times.sorted(), times)
        assertEquals(times.size, times.distinct().size)
    }

    private fun settings(
        goalMl: Int = 2400,
        start: String = "07:00",
        end: String = "23:00",
    ) = HydrationSettings(
        dailyGoalMl = goalMl,
        routineStart = LocalTime.parse(start),
        routineEnd = LocalTime.parse(end),
    )
}
