package com.probablyworks.Akvo.application

class RecordReminderConsumption(
    private val addHydrationEntry: AddHydrationEntry,
) {
    suspend operator fun invoke(reminderId: String, amountMl: Int): Boolean {
        if (reminderId.isBlank() || amountMl <= 0) return false
        return addHydrationEntry.fromReminder(amountMl, reminderId) != null
    }
}
