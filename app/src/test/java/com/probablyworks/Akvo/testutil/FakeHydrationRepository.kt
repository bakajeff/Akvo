package com.probablyworks.Akvo.testutil

import com.probablyworks.Akvo.domain.model.HydrationEntry
import com.probablyworks.Akvo.domain.repository.HydrationRepository
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeHydrationRepository(
    initialEntries: List<HydrationEntry> = emptyList(),
) : HydrationRepository {
    private val entries = MutableStateFlow(initialEntries)
    var addError: Throwable? = null
    var deleteError: Throwable? = null
    var addGate: CompletableDeferred<Unit>? = null
    val addedEntries = mutableListOf<HydrationEntry>()
    val deletedIds = mutableListOf<UUID>()
    private val processedReminderIds = mutableSetOf<String>()
    var observedRange: Pair<Instant, Instant>? = null
        private set

    override fun observeEntriesBetween(
        startInclusive: Instant,
        endExclusive: Instant,
    ): Flow<List<HydrationEntry>> {
        observedRange = startInclusive to endExclusive
        return entries.map { allEntries ->
            allEntries.filter { entry ->
                entry.consumedAt >= startInclusive && entry.consumedAt < endExclusive
            }.sortedBy { it.consumedAt }
        }
    }

    override suspend fun addEntry(entry: HydrationEntry) {
        addGate?.await()
        addError?.let { throw it }
        addedEntries += entry
        entries.value += entry
    }

    override suspend fun addEntryFromReminder(
        entry: HydrationEntry,
        reminderId: String,
    ): Boolean {
        addGate?.await()
        addError?.let { throw it }
        if (!processedReminderIds.add(reminderId)) return false
        addedEntries += entry
        entries.value += entry
        return true
    }

    override suspend fun deleteEntry(id: UUID) {
        deleteError?.let { throw it }
        deletedIds += id
        entries.value = entries.value.filterNot { it.id == id }
    }

    fun emit(entries: List<HydrationEntry>) {
        this.entries.value = entries
    }
}
