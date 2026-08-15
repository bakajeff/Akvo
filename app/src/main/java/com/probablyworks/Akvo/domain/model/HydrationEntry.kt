package com.probablyworks.Akvo.domain.model

import java.time.Instant
import java.util.UUID

data class HydrationEntry(
    val id: UUID,
    val amountMl: Int,
    val consumedAt: Instant,
) {
    init {
        if (amountMl <= 0) throw InvalidHydrationEntryException(amountMl)
    }
}

class InvalidHydrationEntryException(amountMl: Int) :
    IllegalArgumentException("Hydration amount must be positive, but was $amountMl ml.")
