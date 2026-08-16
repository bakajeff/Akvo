package com.probablyworks.Akvo.data.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.probablyworks.Akvo.AkvoApplication

class HydrationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in SupportedActions) return
        val reminderId = intent.getStringExtra(ReminderIntentContract.ExtraReminderId).orEmpty()
        val amountMl = intent.getIntExtra(ReminderIntentContract.ExtraAmountMl, 0)
        val notificationId = intent.getIntExtra(
            ReminderIntentContract.ExtraNotificationId,
            InvalidNotificationId,
        )
        if (reminderId.isBlank() || amountMl <= 0 || notificationId == InvalidNotificationId) {
            Log.w(LogTag, "Ignoring an invalid hydration notification action.")
            return
        }

        val application = context.applicationContext as AkvoApplication
        launchAsync(
            onError = { exception ->
                Log.e(LogTag, "Hydration notification action failed.", exception)
            },
        ) {
            when (intent.action) {
                ReminderIntentContract.ActionDrank -> {
                    application.appContainer.recordReminderConsumption(reminderId, amountMl)
                }
                ReminderIntentContract.ActionSnooze -> {
                    application.appContainer.snoozeHydrationReminder(reminderId, amountMl)
                }
            }
            application.appContainer.hydrationNotificationPublisher.dismiss(notificationId)
        }
    }

    private companion object {
        const val LogTag = "HydrationAction"
        const val InvalidNotificationId = Int.MIN_VALUE
        val SupportedActions = setOf(
            ReminderIntentContract.ActionDrank,
            ReminderIntentContract.ActionSnooze,
        )
    }
}
