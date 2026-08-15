package com.probablyworks.Akvo.application

import com.probablyworks.Akvo.domain.model.InvalidHydrationEntryException
import com.probablyworks.Akvo.testutil.FakeHydrationRepository
import com.probablyworks.Akvo.testutil.FixedClock
import com.probablyworks.Akvo.testutil.FixedIdGenerator
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AddHydrationEntryTest {
    private val instant = Instant.parse("2026-08-15T12:34:56Z")
    private val id = UUID.fromString("00000000-0000-0000-0000-000000000123")

    @Test
    fun `creates and persists entry with injected identity and time`() = runTest {
        val repository = FakeHydrationRepository()
        val useCase = AddHydrationEntry(repository, FixedClock(instant), FixedIdGenerator(id))

        useCase(300)

        val entry = repository.addedEntries.single()
        assertEquals(id, entry.id)
        assertEquals(300, entry.amountMl)
        assertEquals(instant, entry.consumedAt)
    }

    @Test
    fun `zero amount is rejected before persistence`() {
        val repository = FakeHydrationRepository()
        val useCase = AddHydrationEntry(repository, FixedClock(instant), FixedIdGenerator(id))

        assertThrows(InvalidHydrationEntryException::class.java) {
            kotlinx.coroutines.runBlocking { useCase(0) }
        }
        assertEquals(emptyList<Any>(), repository.addedEntries)
    }

    @Test
    fun `negative amount is rejected before persistence`() {
        val repository = FakeHydrationRepository()
        val useCase = AddHydrationEntry(repository, FixedClock(instant), FixedIdGenerator(id))

        assertThrows(InvalidHydrationEntryException::class.java) {
            kotlinx.coroutines.runBlocking { useCase(-100) }
        }
        assertEquals(emptyList<Any>(), repository.addedEntries)
    }
}
