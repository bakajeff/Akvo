package com.probablyworks.Akvo.testutil

import com.probablyworks.Akvo.domain.model.HydrationPlan
import com.probablyworks.Akvo.domain.service.ReminderScheduler
import java.time.Instant

class FakeReminderScheduler : ReminderScheduler {
    val receivedSchedules = mutableListOf<HydrationPlan>()
    var cancelCalls = 0
        private set
    var replaceError: Throwable? = null
    var cancelError: Throwable? = null
    val refreshedSchedules = mutableListOf<HydrationPlan>()
    val oneOffReminders = mutableListOf<OneOffReminder>()

    override suspend fun replaceSchedule(plan: HydrationPlan) {
        replaceError?.let { throw it }
        oneOffReminders.clear()
        receivedSchedules += plan
    }

    override suspend fun refreshSchedule(plan: HydrationPlan) {
        replaceError?.let { throw it }
        refreshedSchedules += plan
    }

    override suspend fun scheduleOneOff(
        reminderId: String,
        amountMl: Int,
        triggerAt: Instant,
    ) {
        replaceError?.let { throw it }
        if (oneOffReminders.none { it.reminderId == reminderId }) {
            oneOffReminders += OneOffReminder(reminderId, amountMl, triggerAt)
        }
    }

    override suspend fun cancelAll() {
        cancelCalls += 1
        cancelError?.let { throw it }
        oneOffReminders.clear()
    }


    data class OneOffReminder(
        val reminderId: String,
        val amountMl: Int,
        val triggerAt: Instant,
    )
}
