package com.probablyworks.Akvo.ui.onboarding

import com.probablyworks.Akvo.domain.model.HydrationPlan
import java.time.LocalTime

data class OnboardingUiState(
    val dailyGoalInput: String = "",
    val routineStart: LocalTime = LocalTime.of(7, 0),
    val routineEnd: LocalTime = LocalTime.of(23, 0),
    val plan: HydrationPlan? = null,
    val validationMessage: OnboardingValidationMessage? = null,
    val isSaving: Boolean = false,
    val isCompleted: Boolean = false,
)

enum class OnboardingValidationMessage {
    InvalidDailyGoal,
    InvalidRoutine,
    SaveFailed,
}
