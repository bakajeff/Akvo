package com.probablyworks.Akvo.data.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.probablyworks.Akvo.MainActivity
import com.probablyworks.Akvo.R

class HydrationNotificationPublisher(
    context: Context,
    private val permissionChecker: AndroidNotificationPermissionChecker,
) {
    private val appContext = context.applicationContext
    private val notificationManager = appContext.getSystemService(NotificationManager::class.java)

    fun show(amountMl: Int, notificationId: Int) {
        if (!permissionChecker.isGranted() || amountMl <= 0) return
        createChannel()
        notificationManager.notify(
            notificationId,
            NotificationCompat.Builder(appContext, ChannelId)
                .setSmallIcon(R.drawable.ic_water_drop)
                .setContentTitle(appContext.getString(R.string.notification_title))
                .setContentText(appContext.getString(R.string.notification_text, amountMl))
                .setContentIntent(contentIntent())
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build(),
        )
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

    private companion object {
        const val ChannelId = "hydration_reminders"
    }
}
