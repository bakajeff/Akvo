package com.probablyworks.Akvo.testutil

import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Test

class FixedIdGeneratorTest {
    @Test
    fun `newId returns the configured identifier`() {
        val id = UUID.fromString("2f82e6f6-2abc-4f9b-a498-5d85cd06f801")
        val idGenerator = FixedIdGenerator(id)

        assertEquals(id, idGenerator.newId())
    }
}
