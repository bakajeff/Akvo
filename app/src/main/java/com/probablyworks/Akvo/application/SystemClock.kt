package com.probablyworks.Akvo.application

import com.probablyworks.Akvo.domain.service.Clock
import java.time.Instant

class SystemClock : Clock {
    override fun now(): Instant = Instant.now()
}
