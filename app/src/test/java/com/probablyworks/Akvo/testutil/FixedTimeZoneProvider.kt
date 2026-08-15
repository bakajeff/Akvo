package com.probablyworks.Akvo.testutil

import com.probablyworks.Akvo.domain.service.TimeZoneProvider
import java.time.ZoneId

class FixedTimeZoneProvider(private val zoneId: ZoneId) : TimeZoneProvider {
    override fun currentZoneId(): ZoneId = zoneId
}
