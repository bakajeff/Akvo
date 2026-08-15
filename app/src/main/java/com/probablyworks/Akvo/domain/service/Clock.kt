package com.probablyworks.Akvo.domain.service

import java.time.Instant

interface Clock {
    fun now(): Instant
}
