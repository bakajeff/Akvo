package com.probablyworks.Akvo.domain.model

import java.time.LocalTime

data class HydrationReminder(
    val time: LocalTime,
    val amountMl: Int,
)
