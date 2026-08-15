package com.probablyworks.Akvo.data.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.edit
import com.probablyworks.Akvo.application.ReminderScheduleCalculator
import com.probablyworks.Akvo.application.ReminderTrigger
import com.probablyworks.Akvo.domain.model.HydrationPlan
import com.probablyworks.Akvo.domain.service.ReminderScheduler
import java.time.Instant
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AndroidReminderScheduler(
    context: Context,
    private val scheduleCalculator: ReminderScheduleCalculator,
) : ReminderScheduler {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(AlarmManager::class.java)
    private val preferences = appContext.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
    private val mutex = Mutex()

    override suspend fun replaceSchedule(plan: HydrationPlan) = mutex.withLock {
        cancelTrackedAlarms()
        val scheduledTriggers = mutableSetOf<String>()
        try {
            scheduleCalculator.calculate(plan).forEach { trigger ->
                alarmManager.set(
                    AlarmManager.RTC_WAKEUP,
                    trigger.triggerAt.toEpochMilli(),
                    pendingIntent(trigger),
                )
                scheduledTriggers += trigger.triggerAt.toEpochMilli().toString()
            }
        } finally {
            preferences.edit { putStringSet(ScheduledTriggersKey, scheduledTriggers) }
        }
    }

    override suspend fun cancelAll() = mutex.withLock {
        cancelTrackedAlarms()
    }

    private fun cancelTrackedAlarms() {
        preferences.getStringSet(ScheduledTriggersKey, emptySet()).orEmpty().forEach { value ->
            value.toLongOrNull()?.let { epochMillis ->
                alarmManager.cancel(pendingIntent(Instant.ofEpochMilli(epochMillis)))
            }
        }
        preferences.edit { remove(ScheduledTriggersKey) }
    }

    private fun pendingIntent(trigger: ReminderTrigger): PendingIntent = PendingIntent.getBroadcast(
        appContext,
        reminderRequestCode(trigger.triggerAt),
        reminderIntent(trigger.triggerAt).putExtra(ReminderIntentContract.ExtraAmountMl, trigger.amountMl),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun pendingIntent(triggerAt: Instant): PendingIntent = PendingIntent.getBroadcast(
        appContext,
        reminderRequestCode(triggerAt),
        reminderIntent(triggerAt),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun reminderIntent(triggerAt: Instant): Intent = Intent(
        ReminderIntentContract.ActionShowReminder,
        Uri.Builder()
            .scheme(ReminderIntentContract.ReminderUriScheme)
            .authority(ReminderIntentContract.ReminderUriHost)
            .appendPath(triggerAt.toEpochMilli().toString())
            .build(),
        appContext,
        HydrationReminderReceiver::class.java,
    )

    private companion object {
        const val PreferencesName = "scheduled_hydration_reminders"
        const val ScheduledTriggersKey = "trigger_epoch_millis"
    }
}
