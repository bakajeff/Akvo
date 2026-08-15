package com.probablyworks.Akvo.testutil

import com.probablyworks.Akvo.domain.service.Clock
import java.time.Instant

class FixedClock(private val instant: Instant) : Clock {
    override fun now(): Instant = instant
}
