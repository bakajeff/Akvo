package com.probablyworks.Akvo.data.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.probablyworks.Akvo.AkvoApplication

class HydrationReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderIntentContract.ActionShowReminder) return
        val amountMl = intent.getIntExtra(ReminderIntentContract.ExtraAmountMl, 0)
        val triggerAt = intent.getLongExtra(
            ReminderIntentContract.ExtraTriggerAtEpochMillis,
            intent.data?.lastPathSegment?.toLongOrNull() ?: 0L,
        )
        val reminderId = intent.getStringExtra(ReminderIntentContract.ExtraReminderId)
            ?: triggerAt.takeIf { it > 0 }?.let { "scheduled:$it" }
            ?: return
        val application = context.applicationContext as AkvoApplication
        application.appContainer.hydrationNotificationPublisher.show(
            amountMl = amountMl,
            reminderId = reminderId,
            notificationId = reminderId.hashCode(),
        )

        // A later app resume or alarm retries a failed best-effort refresh.
        launchAsync {
            refreshReminderSchedule(application.appContainer)
        }
    }
}
