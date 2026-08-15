package com.probablyworks.Akvo.application

import com.probablyworks.Akvo.domain.model.HydrationPlan
import com.probablyworks.Akvo.domain.service.Clock
import com.probablyworks.Akvo.domain.service.TimeZoneProvider

class ReminderScheduleCalculator(
    private val clock: Clock,
    private val timeZoneProvider: TimeZoneProvider,
) {
    fun calculate(plan: HydrationPlan): List<ReminderTrigger> {
        val now = clock.now()
        val zoneId = timeZoneProvider.currentZoneId()
        val today = now.atZone(zoneId).toLocalDate()

        return (0L until SchedulingHorizonDays).flatMap { dayOffset ->
            val date = today.plusDays(dayOffset)
            plan.reminders.mapNotNull { reminder ->
                val triggerAt = date.atTime(reminder.time).atZone(zoneId).toInstant()
                if (triggerAt > now) ReminderTrigger(triggerAt, reminder.amountMl) else null
            }
        }.sortedBy(ReminderTrigger::triggerAt)
    }

    private companion object {
        const val SchedulingHorizonDays = 2L
    }
}
