package com.probablyworks.Akvo.application

import com.probablyworks.Akvo.domain.model.HydrationPlan
import com.probablyworks.Akvo.domain.model.HydrationReminder
import com.probablyworks.Akvo.testutil.FixedClock
import com.probablyworks.Akvo.testutil.FixedTimeZoneProvider
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderScheduleCalculatorTest {
    @Test
    fun `only strictly future reminders are included for today`() {
        val calculator = calculator("2026-08-15T17:20:00Z", "America/Fortaleza")
        val plan = planAt(13, 14, 15, 17)

        val result = calculator.calculate(plan)

        assertEquals(
            listOf(
                "2026-08-15T18:00:00Z",
                "2026-08-15T20:00:00Z",
                "2026-08-16T16:00:00Z",
                "2026-08-16T17:00:00Z",
                "2026-08-16T18:00:00Z",
                "2026-08-16T20:00:00Z",
            ).map(Instant::parse),
            result.map(ReminderTrigger::triggerAt),
        )
    }

    @Test
    fun `next local day is generated in an explicit non UTC timezone`() {
        val calculator = calculator("2026-08-16T01:30:00Z", "America/Fortaleza")

        val result = calculator.calculate(planAt(7))

        assertEquals(
            listOf(
                Instant.parse("2026-08-16T10:00:00Z"),
            ),
            result.map(ReminderTrigger::triggerAt),
        )
    }

    @Test
    fun `DST gap is resolved using timezone rules`() {
        val calculator = calculator("2026-03-08T05:00:00Z", "America/New_York")

        val result = calculator.calculate(planAt(2))

        assertEquals(Instant.parse("2026-03-08T07:00:00Z"), result.first().triggerAt)
        assertEquals(Instant.parse("2026-03-09T06:00:00Z"), result.last().triggerAt)
    }

    private fun calculator(now: String, zone: String) = ReminderScheduleCalculator(
        FixedClock(Instant.parse(now)),
        FixedTimeZoneProvider(ZoneId.of(zone)),
    )

    private fun planAt(vararg hours: Int) = HydrationPlan(
        dailyGoalMl = hours.size * 300,
        suggestedDoseMl = 300,
        interval = Duration.ofHours(1),
        reminders = hours.map { HydrationReminder(LocalTime.of(it, 0), 300) },
    )
}
