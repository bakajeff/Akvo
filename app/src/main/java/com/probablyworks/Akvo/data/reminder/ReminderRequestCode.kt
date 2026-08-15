package com.probablyworks.Akvo.data.reminder

import java.time.Instant
import java.time.ZoneOffset

internal fun reminderRequestCode(triggerAt: Instant): Int {
    val utcDateTime = triggerAt.atZone(ZoneOffset.UTC)
    val minuteOfDay = utcDateTime.hour * 60 + utcDateTime.minute
    return Math.toIntExact(utcDateTime.toLocalDate().toEpochDay() * MinutesPerDay + minuteOfDay)
}

private const val MinutesPerDay = 24L * 60L
