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
        cancelMainAlarms()
        cancelOneOffAlarms()
        scheduleMainAlarms(plan)
    }

    override suspend fun refreshSchedule(plan: HydrationPlan) = mutex.withLock {
        cancelMainAlarms()
        scheduleMainAlarms(plan)
    }

    override suspend fun scheduleOneOff(
        reminderId: String,
        amountMl: Int,
        triggerAt: Instant,
    ) = mutex.withLock {
        require(reminderId.isNotBlank()) { "Reminder ID must not be blank." }
        require(amountMl > 0) { "Reminder amount must be positive." }
        val tracked = trackedOneOffs()
        if (tracked.any { it.reminderId == reminderId }) return@withLock

        alarmManager.set(
            AlarmManager.RTC_WAKEUP,
            triggerAt.toEpochMilli(),
            oneOffPendingIntent(reminderId, amountMl, triggerAt),
        )
        preferences.edit {
            putStringSet(OneOffRemindersKey, (tracked + TrackedOneOff(reminderId, triggerAt)).mapTo(mutableSetOf()) { it.encode() })
        }
    }

    override suspend fun cancelAll() = mutex.withLock {
        cancelMainAlarms()
        cancelOneOffAlarms()
    }

    private fun scheduleMainAlarms(plan: HydrationPlan) {
        val scheduledTriggers = mutableSetOf<String>()
        try {
            scheduleCalculator.calculate(plan).forEach { trigger ->
                alarmManager.set(
                    AlarmManager.RTC_WAKEUP,
                    trigger.triggerAt.toEpochMilli(),
                    mainPendingIntent(trigger),
                )
                scheduledTriggers += trigger.triggerAt.toEpochMilli().toString()
            }
        } finally {
            preferences.edit { putStringSet(MainTriggersKey, scheduledTriggers) }
        }
    }

    private fun cancelMainAlarms() {
        preferences.getStringSet(MainTriggersKey, emptySet()).orEmpty().forEach { value ->
            value.toLongOrNull()?.let { epochMillis ->
                alarmManager.cancel(mainPendingIntent(Instant.ofEpochMilli(epochMillis)))
            }
        }
        preferences.edit { remove(MainTriggersKey) }
    }

    private fun cancelOneOffAlarms() {
        trackedOneOffs().forEach { tracked ->
            alarmManager.cancel(oneOffPendingIntent(tracked.reminderId, tracked.triggerAt))
        }
        preferences.edit { remove(OneOffRemindersKey) }
    }

    private fun trackedOneOffs(): Set<TrackedOneOff> = preferences
        .getStringSet(OneOffRemindersKey, emptySet())
        .orEmpty()
        .mapNotNull(TrackedOneOff::decode)
        .toSet()

    private fun mainPendingIntent(trigger: ReminderTrigger): PendingIntent = PendingIntent.getBroadcast(
        appContext,
        reminderRequestCode(trigger.triggerAt),
        mainReminderIntent(trigger.triggerAt)
            .putExtra(ReminderIntentContract.ExtraAmountMl, trigger.amountMl)
            .putExtra(ReminderIntentContract.ExtraReminderId, mainReminderId(trigger.triggerAt)),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun mainPendingIntent(triggerAt: Instant): PendingIntent = PendingIntent.getBroadcast(
        appContext,
        reminderRequestCode(triggerAt),
        mainReminderIntent(triggerAt),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun oneOffPendingIntent(
        reminderId: String,
        amountMl: Int,
        triggerAt: Instant,
    ): PendingIntent = PendingIntent.getBroadcast(
        appContext,
        reminderId.hashCode(),
        oneOffReminderIntent(reminderId)
            .putExtra(ReminderIntentContract.ExtraAmountMl, amountMl)
            .putExtra(ReminderIntentContract.ExtraReminderId, reminderId)
            .putExtra(ReminderIntentContract.ExtraTriggerAtEpochMillis, triggerAt.toEpochMilli()),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun oneOffPendingIntent(reminderId: String, triggerAt: Instant): PendingIntent =
        PendingIntent.getBroadcast(
            appContext,
            reminderId.hashCode(),
            oneOffReminderIntent(reminderId)
                .putExtra(ReminderIntentContract.ExtraTriggerAtEpochMillis, triggerAt.toEpochMilli()),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun mainReminderIntent(triggerAt: Instant): Intent = Intent(
        ReminderIntentContract.ActionShowReminder,
        Uri.Builder()
            .scheme(ReminderIntentContract.ReminderUriScheme)
            .authority(ReminderIntentContract.ReminderUriHost)
            .appendPath(triggerAt.toEpochMilli().toString())
            .build(),
        appContext,
        HydrationReminderReceiver::class.java,
    )

    private fun oneOffReminderIntent(reminderId: String): Intent = Intent(
        ReminderIntentContract.ActionShowReminder,
        Uri.Builder()
            .scheme(ReminderIntentContract.ReminderUriScheme)
            .authority(ReminderIntentContract.OneOffReminderUriHost)
            .appendPath(reminderId)
            .build(),
        appContext,
        HydrationReminderReceiver::class.java,
    )

    private fun mainReminderId(triggerAt: Instant): String = "scheduled:${triggerAt.toEpochMilli()}"

    private data class TrackedOneOff(
        val reminderId: String,
        val triggerAt: Instant,
    ) {
        fun encode(): String = "$reminderId$RecordSeparator${triggerAt.toEpochMilli()}"

        companion object {
            fun decode(value: String): TrackedOneOff? {
                val separatorIndex = value.lastIndexOf(RecordSeparator)
                if (separatorIndex <= 0) return null
                val epochMillis = value.substring(separatorIndex + 1).toLongOrNull() ?: return null
                return TrackedOneOff(
                    reminderId = value.substring(0, separatorIndex),
                    triggerAt = Instant.ofEpochMilli(epochMillis),
                )
            }
        }
    }

    private companion object {
        const val PreferencesName = "scheduled_hydration_reminders"
        const val MainTriggersKey = "trigger_epoch_millis"
        const val OneOffRemindersKey = "one_off_reminders"
        const val RecordSeparator = "|"
    }
}
