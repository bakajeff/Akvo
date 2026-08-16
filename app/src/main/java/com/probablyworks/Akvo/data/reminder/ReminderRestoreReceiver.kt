package com.probablyworks.Akvo.data.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.probablyworks.Akvo.AkvoApplication

class ReminderRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in SupportedActions) return
        val application = context.applicationContext as AkvoApplication
        // Restoration is best effort and will be retried when the app resumes.
        launchAsync {
            restoreReminderSchedule(application.appContainer)
        }
    }

    private companion object {
        val SupportedActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
        )
    }
}
