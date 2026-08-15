package com.probablyworks.Akvo.data.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.probablyworks.Akvo.AkvoApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReminderRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in SupportedActions) return
        val application = context.applicationContext as AkvoApplication
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                restoreReminderSchedule(application.appContainer)
            } catch (_: Exception) {
                // Restoration is best effort and will be retried when the app resumes.
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        val SupportedActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
        )
    }
}
