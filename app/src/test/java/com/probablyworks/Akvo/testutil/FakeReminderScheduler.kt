package com.probablyworks.Akvo.testutil

import com.probablyworks.Akvo.domain.model.HydrationPlan
import com.probablyworks.Akvo.domain.service.ReminderScheduler

class FakeReminderScheduler : ReminderScheduler {
    val receivedSchedules = mutableListOf<HydrationPlan>()
    var cancelCalls = 0
        private set
    var replaceError: Throwable? = null
    var cancelError: Throwable? = null

    override suspend fun replaceSchedule(plan: HydrationPlan) {
        replaceError?.let { throw it }
        receivedSchedules += plan
    }

    override suspend fun cancelAll() {
        cancelCalls += 1
        cancelError?.let { throw it }
    }
}
