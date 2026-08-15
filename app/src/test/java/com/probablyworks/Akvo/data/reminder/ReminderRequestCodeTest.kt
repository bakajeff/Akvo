package com.probablyworks.Akvo.data.reminder

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ReminderRequestCodeTest {
    @Test
    fun `same trigger always produces the same request code`() {
        val trigger = Instant.parse("2026-08-15T18:00:00Z")

        assertEquals(reminderRequestCode(trigger), reminderRequestCode(trigger))
    }

    @Test
    fun `different scheduled minutes produce different request codes`() {
        assertNotEquals(
            reminderRequestCode(Instant.parse("2026-08-15T18:00:00Z")),
            reminderRequestCode(Instant.parse("2026-08-16T18:00:00Z")),
        )
    }
}
