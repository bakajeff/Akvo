package com.probablyworks.Akvo.domain.model

import java.time.LocalTime

data class HydrationSettings(
    val dailyGoalMl: Int,
    val routineStart: LocalTime,
    val routineEnd: LocalTime,
    val notificationsEnabled: Boolean = false,
)
