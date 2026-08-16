package com.probablyworks.Akvo.data.reminder

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.probablyworks.Akvo.domain.service.NotificationPermissionChecker

class AndroidNotificationPermissionChecker(
    private val context: Context,
) : NotificationPermissionChecker {
    override fun isGranted(): Boolean = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
}
