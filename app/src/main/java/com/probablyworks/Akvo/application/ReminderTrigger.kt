package com.probablyworks.Akvo.application

import java.time.Instant

data class ReminderTrigger(
    val triggerAt: Instant,
    val amountMl: Int,
)
