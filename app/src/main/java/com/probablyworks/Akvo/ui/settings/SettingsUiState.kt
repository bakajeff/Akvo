package com.probablyworks.Akvo.ui.settings

import com.probablyworks.Akvo.domain.model.HydrationPlan
import java.time.LocalTime

sealed interface SettingsUiState {
    data object Loading : SettingsUiState

    data object LoadFailed : SettingsUiState

    data class Ready(
        val dailyGoalInput: String,
        val routineStart: LocalTime,
        val routineEnd: LocalTime,
        val notificationsEnabled: Boolean,
        val plan: HydrationPlan?,
        val hasUnsavedChanges: Boolean,
        val isSaving: Boolean,
        val validation: SettingsValidation?,
        val feedback: SettingsFeedback?,
        val requiresNotificationPermission: Boolean,
        val showDiscardDialog: Boolean,
    ) : SettingsUiState
}

enum class SettingsValidation {
    InvalidDailyGoal,
    InvalidRoutine,
}

enum class SettingsFeedback {
    Saved,
    SaveFailed,
    RemindersUpdateFailed,
    NotificationPermissionRequired,
}
