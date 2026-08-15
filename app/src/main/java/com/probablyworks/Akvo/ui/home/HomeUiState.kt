package com.probablyworks.Akvo.ui.home

import com.probablyworks.Akvo.domain.model.HydrationPlan
import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.domain.model.HydrationEntry
import java.time.LocalDate
import java.time.ZoneId

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Ready(
        val settings: HydrationSettings,
        val plan: HydrationPlan,
        val date: LocalDate,
        val zoneId: ZoneId,
        val entries: List<HydrationEntry>,
        val consumedTodayMl: Long,
        val remainingMl: Long,
        val progress: Float,
        val visualProgress: Float,
        val quickAmountsMl: List<Int>,
        val isAdding: Boolean,
        val addError: Boolean,
        val notificationPermissionGranted: Boolean,
        val isUpdatingReminders: Boolean,
        val reminderError: ReminderUiError?,
    ) : HomeUiState
}

enum class ReminderUiError {
    PermissionRequired,
    UpdateFailed,
}
