package com.probablyworks.Akvo.domain.service

fun interface NotificationPermissionChecker {
    fun isGranted(): Boolean
}
