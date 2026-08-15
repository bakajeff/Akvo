package com.probablyworks.Akvo.application

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DayInstantRange(
    val startInclusive: Instant,
    val endExclusive: Instant,
) {
    companion object {
        fun forDate(date: LocalDate, zoneId: ZoneId): DayInstantRange = DayInstantRange(
            startInclusive = date.atStartOfDay(zoneId).toInstant(),
            endExclusive = date.plusDays(1).atStartOfDay(zoneId).toInstant(),
        )
    }
}
