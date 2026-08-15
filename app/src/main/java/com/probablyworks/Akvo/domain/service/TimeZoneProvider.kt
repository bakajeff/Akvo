package com.probablyworks.Akvo.domain.service

import java.time.ZoneId

fun interface TimeZoneProvider {
    fun currentZoneId(): ZoneId
}
