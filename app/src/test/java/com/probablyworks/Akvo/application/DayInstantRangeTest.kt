package com.probablyworks.Akvo.application

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class DayInstantRangeTest {
    @Test
    fun `UTC day uses midnight boundaries`() {
        val range = DayInstantRange.forDate(LocalDate.of(2026, 8, 15), ZoneId.of("UTC"))

        assertEquals(Instant.parse("2026-08-15T00:00:00Z"), range.startInclusive)
        assertEquals(Instant.parse("2026-08-16T00:00:00Z"), range.endExclusive)
    }

    @Test
    fun `Fortaleza day converts local midnight to UTC`() {
        val range = DayInstantRange.forDate(
            LocalDate.of(2026, 8, 15),
            ZoneId.of("America/Fortaleza"),
        )

        assertEquals(Instant.parse("2026-08-15T03:00:00Z"), range.startInclusive)
        assertEquals(Instant.parse("2026-08-16T03:00:00Z"), range.endExclusive)
    }

    @Test
    fun `day boundaries honor daylight saving transitions`() {
        val range = DayInstantRange.forDate(
            LocalDate.of(2026, 3, 8),
            ZoneId.of("America/New_York"),
        )

        assertEquals(Duration.ofHours(23), Duration.between(range.startInclusive, range.endExclusive))
    }
}
