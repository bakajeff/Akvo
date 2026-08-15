package com.probablyworks.Akvo.data.hydration

import com.probablyworks.Akvo.domain.model.HydrationEntry
import com.probablyworks.Akvo.domain.repository.HydrationRepository
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomHydrationRepository(
    private val hydrationEntryDao: HydrationEntryDao,
) : HydrationRepository {
    override fun observeEntriesBetween(
        startInclusive: Instant,
        endExclusive: Instant,
    ): Flow<List<HydrationEntry>> = hydrationEntryDao.observeBetween(
        startInclusiveEpochMillis = startInclusive.toEpochMilli(),
        endExclusiveEpochMillis = endExclusive.toEpochMilli(),
    ).map { entries -> entries.map(HydrationEntryEntity::toDomain) }

    override suspend fun addEntry(entry: HydrationEntry) {
        hydrationEntryDao.insert(entry.toEntity(sourceReminderId = null))
    }

    override suspend fun addEntryFromReminder(
        entry: HydrationEntry,
        reminderId: String,
    ): Boolean {
        require(reminderId.isNotBlank()) { "Reminder ID must not be blank." }
        return hydrationEntryDao.insertFromReminder(
            entry.toEntity(sourceReminderId = reminderId),
        ) != InsertConflict
    }

    override suspend fun deleteEntry(id: UUID) {
        hydrationEntryDao.deleteById(id.toString())
    }
}

private fun HydrationEntry.toEntity(sourceReminderId: String?) = HydrationEntryEntity(
    id = id.toString(),
    amountMl = amountMl,
    consumedAtEpochMillis = consumedAt.toEpochMilli(),
    sourceReminderId = sourceReminderId,
)

private fun HydrationEntryEntity.toDomain() = HydrationEntry(
    id = UUID.fromString(id),
    amountMl = amountMl,
    consumedAt = Instant.ofEpochMilli(consumedAtEpochMillis),
)

private const val InsertConflict = -1L
