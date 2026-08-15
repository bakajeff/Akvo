package com.probablyworks.Akvo.domain.repository

import com.probablyworks.Akvo.domain.model.HydrationEntry
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.flow.Flow

interface HydrationRepository {
    fun observeEntriesBetween(
        startInclusive: Instant,
        endExclusive: Instant,
    ): Flow<List<HydrationEntry>>

    suspend fun addEntry(entry: HydrationEntry)
    suspend fun addEntryFromReminder(entry: HydrationEntry, reminderId: String): Boolean
    suspend fun deleteEntry(id: UUID)
}
