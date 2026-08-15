package com.probablyworks.Akvo.data.hydration

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.probablyworks.Akvo.domain.model.HydrationEntry
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomHydrationRepositoryTest {
    private lateinit var database: AkvoDatabase
    private lateinit var repository: RoomHydrationRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AkvoDatabase::class.java,
        ).allowMainThreadQueries().build()
        repository = RoomHydrationRepository(database.hydrationEntryDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun entriesArePersistedMappedAndOrdered() = runTest {
        val later = entry(500, "2026-08-15T18:00:00Z", 2)
        val earlier = entry(150, "2026-08-15T08:00:00Z", 1)
        repository.addEntry(later)
        repository.addEntry(earlier)

        val result = repository.observeEntriesBetween(
            Instant.parse("2026-08-15T00:00:00Z"),
            Instant.parse("2026-08-16T00:00:00Z"),
        ).first()

        assertEquals(listOf(earlier, later), result)
    }

    @Test
    fun queryUsesInclusiveStartAndExclusiveEnd() = runTest {
        val atStart = entry(150, "2026-08-15T03:00:00Z", 1)
        val beforeEnd = entry(300, "2026-08-16T02:59:59.999Z", 2)
        val atEnd = entry(500, "2026-08-16T03:00:00Z", 3)
        listOf(atStart, beforeEnd, atEnd).forEach { repository.addEntry(it) }

        val result = repository.observeEntriesBetween(
            Instant.parse("2026-08-15T03:00:00Z"),
            Instant.parse("2026-08-16T03:00:00Z"),
        ).first()

        assertEquals(listOf(atStart, beforeEnd), result)
    }

    @Test
    fun deletionRemovesOnlyTheSelectedEntry() = runTest {
        val kept = entry(150, "2026-08-15T08:00:00Z", 1)
        val deleted = entry(300, "2026-08-15T09:00:00Z", 2)
        repository.addEntry(kept)
        repository.addEntry(deleted)

        repository.deleteEntry(deleted.id)

        val result = repository.observeEntriesBetween(
            Instant.parse("2026-08-15T00:00:00Z"),
            Instant.parse("2026-08-16T00:00:00Z"),
        ).first()
        assertEquals(listOf(kept), result)
    }

    @Test
    fun sameReminderOccurrenceIsInsertedOnlyOnce() = runTest {
        val first = entry(300, "2026-08-15T17:12:00Z", 1)
        val duplicate = entry(300, "2026-08-15T17:12:01Z", 2)

        assertEquals(true, repository.addEntryFromReminder(first, "R1"))
        assertEquals(false, repository.addEntryFromReminder(duplicate, "R1"))

        val result = repository.observeEntriesBetween(
            Instant.parse("2026-08-15T00:00:00Z"),
            Instant.parse("2026-08-16T00:00:00Z"),
        ).first()
        assertEquals(listOf(first), result)
    }

    @Test
    fun concurrentDuplicateReminderActionsProduceOneEntry() = runTest {
        val results = coroutineScope {
            listOf(
                entry(300, "2026-08-15T17:12:00Z", 1),
                entry(300, "2026-08-15T17:12:01Z", 2),
            ).map { candidate ->
                async { repository.addEntryFromReminder(candidate, "R1") }
            }.awaitAll()
        }

        assertEquals(1, results.count { it })
        val entries = repository.observeEntriesBetween(
            Instant.parse("2026-08-15T00:00:00Z"),
            Instant.parse("2026-08-16T00:00:00Z"),
        ).first()
        assertEquals(1, entries.size)
    }

    @Test
    fun manualEntriesAreNotDeduplicated() = runTest {
        repository.addEntry(entry(300, "2026-08-15T17:12:00Z", 1))
        repository.addEntry(entry(300, "2026-08-15T17:12:00Z", 2))

        val entries = repository.observeEntriesBetween(
            Instant.parse("2026-08-15T00:00:00Z"),
            Instant.parse("2026-08-16T00:00:00Z"),
        ).first()
        assertEquals(2, entries.size)
    }

    private fun entry(amount: Int, instant: String, id: Long) = HydrationEntry(
        id = UUID(0, id),
        amountMl = amount,
        consumedAt = Instant.parse(instant),
    )
}
