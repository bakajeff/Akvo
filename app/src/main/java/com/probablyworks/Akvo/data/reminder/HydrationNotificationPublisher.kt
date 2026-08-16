package com.probablyworks.Akvo.data.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import com.probablyworks.Akvo.MainActivity
import com.probablyworks.Akvo.R
import com.probablyworks.Akvo.domain.service.NotificationPermissionChecker

class HydrationNotificationPublisher(
    context: Context,
    private val permissionChecker: NotificationPermissionChecker,
) {
    private val appContext = context.applicationContext
    private val notificationManager = appContext.getSystemService(NotificationManager::class.java)

    fun show(amountMl: Int, reminderId: String, notificationId: Int) {
        if (!permissionChecker.isGranted() || amountMl <= 0 || reminderId.isBlank()) return
        createChannel()
        notificationManager.notify(
            notificationId,
            NotificationCompat.Builder(appContext, ChannelId)
                .setSmallIcon(R.drawable.ic_water_drop)
                .setContentTitle(appContext.getString(R.string.notification_title))
                .setContentText(appContext.getString(R.string.notification_text, amountMl))
                .setContentIntent(contentIntent())
                .addAction(
                    R.drawable.ic_water_drop,
                    appContext.getString(R.string.notification_action_drank),
                    actionIntent(ReminderIntentContract.ActionDrank, reminderId, amountMl, notificationId),
                )
                .addAction(
                    R.drawable.ic_water_drop,
                    appContext.getString(R.string.notification_action_snooze),
                    actionIntent(ReminderIntentContract.ActionSnooze, reminderId, amountMl, notificationId),
                )
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build(),
        )
    }

    fun dismiss(notificationId: Int) {
        notificationManager.cancel(notificationId)
    }

    private fun createChannel() {
        notificationManager.createNotificationChannel(
            NotificationChannel(
                ChannelId,
                appContext.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = appContext.getString(R.string.notification_channel_description)
            },
        )
    }

    private fun contentIntent(): PendingIntent = PendingIntent.getActivity(
        appContext,
        0,
        Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun actionIntent(
        action: String,
        reminderId: String,
        amountMl: Int,
        notificationId: Int,
    ): PendingIntent = PendingIntent.getBroadcast(
        appContext,
        "$action:$reminderId".hashCode(),
        Intent(
            action,
            Uri.Builder()
                .scheme(ReminderIntentContract.ReminderUriScheme)
                .authority(ReminderIntentContract.ActionUriHost)
                .appendPath(action.substringAfterLast('.'))
                .appendPath(reminderId)
                .build(),
            appContext,
            HydrationActionReceiver::class.java,
        ).apply {
            putExtra(ReminderIntentContract.ExtraReminderId, reminderId)
            putExtra(ReminderIntentContract.ExtraAmountMl, amountMl)
            putExtra(ReminderIntentContract.ExtraNotificationId, notificationId)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        const val ChannelId = "hydration_reminders"
    }
}
