package com.probablyworks.Akvo.data.reminder

internal object ReminderIntentContract {
    const val ActionShowReminder = "com.probablyworks.Akvo.action.SHOW_HYDRATION_REMINDER"
    const val ActionDrank = "com.probablyworks.Akvo.action.DRANK"
    const val ActionSnooze = "com.probablyworks.Akvo.action.SNOOZE"
    const val ExtraAmountMl = "amount_ml"
    const val ExtraReminderId = "reminder_id"
    const val ExtraNotificationId = "notification_id"
    const val ExtraTriggerAtEpochMillis = "trigger_at_epoch_millis"
    const val ReminderUriScheme = "akvo"
    const val ReminderUriHost = "hydration-reminder"
    const val OneOffReminderUriHost = "one-off-hydration-reminder"
    const val ActionUriHost = "hydration-action"
}
