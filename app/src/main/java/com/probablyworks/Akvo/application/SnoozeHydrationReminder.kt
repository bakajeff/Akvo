package com.probablyworks.Akvo.application

import com.probablyworks.Akvo.domain.service.Clock
import com.probablyworks.Akvo.domain.service.ReminderScheduler
import com.probablyworks.Akvo.domain.repository.SettingsRepository
import java.time.Duration
import kotlinx.coroutines.flow.first

class SnoozeHydrationReminder(
    private val reminderScheduler: ReminderScheduler,
    private val clock: Clock,
    private val settingsRepository: SettingsRepository,
) {
    suspend operator fun invoke(reminderId: String, amountMl: Int): Boolean {
        if (reminderId.isBlank() || amountMl <= 0) return false
        if (settingsRepository.observeSettings().first()?.notificationsEnabled != true) return false
        reminderScheduler.scheduleOneOff(
            reminderId = "$reminderId$SnoozeIdSuffix",
            amountMl = amountMl,
            triggerAt = clock.now().plus(SnoozeDuration),
        )
        return true
    }

    companion object {
        val SnoozeDuration: Duration = Duration.ofMinutes(15)
        const val SnoozeIdSuffix = ":snooze"
    }
}
