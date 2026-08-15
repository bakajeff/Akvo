package com.probablyworks.Akvo.application

import com.probablyworks.Akvo.domain.service.TimeZoneProvider
import java.time.ZoneId

class SystemTimeZoneProvider : TimeZoneProvider {
    override fun currentZoneId(): ZoneId = ZoneId.systemDefault()
}
