package com.probablyworks.Akvo.testutil

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class FixedClockTest {
    @Test
    fun `now returns the configured instant`() {
        val instant = Instant.parse("2026-08-15T12:30:00Z")
        val clock = FixedClock(instant)

        assertEquals(instant, clock.now())
    }
}
