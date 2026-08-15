package com.probablyworks.Akvo.application

import com.probablyworks.Akvo.domain.model.HydrationEntry
import com.probablyworks.Akvo.domain.repository.HydrationRepository
import com.probablyworks.Akvo.domain.service.Clock
import com.probablyworks.Akvo.domain.service.IdGenerator

class AddHydrationEntry(
    private val hydrationRepository: HydrationRepository,
    private val clock: Clock,
    private val idGenerator: IdGenerator,
) {
    suspend operator fun invoke(amountMl: Int): HydrationEntry {
        val entry = HydrationEntry(
            id = idGenerator.newId(),
            amountMl = amountMl,
            consumedAt = clock.now(),
        )
        hydrationRepository.addEntry(entry)
        return entry
    }

    suspend fun fromReminder(amountMl: Int, reminderId: String): HydrationEntry? {
        require(reminderId.isNotBlank()) { "Reminder ID must not be blank." }
        val entry = HydrationEntry(
            id = idGenerator.newId(),
            amountMl = amountMl,
            consumedAt = clock.now(),
        )
        return entry.takeIf {
            hydrationRepository.addEntryFromReminder(entry, reminderId)
        }
    }
}
