package com.probablyworks.Akvo.application

import com.probablyworks.Akvo.domain.service.IdGenerator
import com.probablyworks.Akvo.testutil.FakeHydrationRepository
import com.probablyworks.Akvo.testutil.FixedClock
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordReminderConsumptionTest {
    private val instant = Instant.parse("2026-08-15T17:12:00Z")
    private val firstId = UUID.fromString("00000000-0000-0000-0000-000000000101")
    private val secondId = UUID.fromString("00000000-0000-0000-0000-000000000102")

    @Test
    fun `records exact reminder amount with injected time and id`() = runTest {
        val repository = FakeHydrationRepository()
        val action = action(repository)

        assertTrue(action("R1", 300))

        val entry = repository.addedEntries.single()
        assertEquals(firstId, entry.id)
        assertEquals(300, entry.amountMl)
        assertEquals(instant, entry.consumedAt)
    }

    @Test
    fun `invalid reminder data does not persist`() = runTest {
        val repository = FakeHydrationRepository()
        val action = action(repository)

        assertFalse(action("R1", 0))
        assertFalse(action("R1", -100))
        assertFalse(action("", 300))
        assertEquals(emptyList<Any>(), repository.addedEntries)
    }

    @Test
    fun `same reminder occurrence is recorded at most once`() = runTest {
        val repository = FakeHydrationRepository()
        val action = action(repository)

        assertTrue(action("R1", 300))
        assertFalse(action("R1", 300))

        assertEquals(1, repository.addedEntries.size)
    }

    @Test
    fun `different reminder occurrences create separate entries`() = runTest {
        val repository = FakeHydrationRepository()
        val action = action(repository)

        assertTrue(action("R1", 300))
        assertTrue(action("R2", 300))

        assertEquals(listOf(firstId, secondId), repository.addedEntries.map { it.id })
    }

    private fun action(repository: FakeHydrationRepository) = RecordReminderConsumption(
        AddHydrationEntry(
            repository,
            FixedClock(instant),
            SequenceIdGenerator(listOf(firstId, secondId)),
        ),
    )

    private class SequenceIdGenerator(private val ids: List<UUID>) : IdGenerator {
        private var index = 0
        override fun newId(): UUID = ids[index++ % ids.size]
    }
}
