package com.probablyworks.Akvo.ui.onboarding

import androidx.lifecycle.ViewModel
import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.domain.service.HydrationPlanningEngine
import com.probablyworks.Akvo.domain.service.InvalidHydrationSettingsException
import java.time.LocalTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class OnboardingViewModel(
    private val hydrationPlanningEngine: HydrationPlanningEngine,
) : ViewModel() {
    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun onDailyGoalChanged(input: String) {
        if (input.isNotEmpty() && !input.all(Char::isDigit)) return
        _uiState.update {
            it.copy(
                dailyGoalInput = input,
                plan = null,
                validationMessage = null,
                isCompleted = false,
            )
        }
    }

    fun onRoutineStartChanged(time: LocalTime) {
        _uiState.update {
            it.copy(
                routineStart = time,
                plan = null,
                validationMessage = null,
                isCompleted = false,
            )
        }
    }

    fun onRoutineEndChanged(time: LocalTime) {
        _uiState.update {
            it.copy(
                routineEnd = time,
                plan = null,
                validationMessage = null,
                isCompleted = false,
            )
        }
    }

    fun onGeneratePlan() {
        val currentState = _uiState.value
        val dailyGoalMl = currentState.dailyGoalInput.toIntOrNull()
        if (dailyGoalMl == null) {
            showValidation(OnboardingValidationMessage.InvalidDailyGoal)
            return
        }

        try {
            val plan = hydrationPlanningEngine.createPlan(
                HydrationSettings(
                    dailyGoalMl = dailyGoalMl,
                    routineStart = currentState.routineStart,
                    routineEnd = currentState.routineEnd,
                ),
            )
            _uiState.update {
                it.copy(plan = plan, validationMessage = null, isCompleted = false)
            }
        } catch (_: InvalidHydrationSettingsException) {
            val validation = if (currentState.routineStart >= currentState.routineEnd) {
                OnboardingValidationMessage.InvalidRoutine
            } else {
                OnboardingValidationMessage.InvalidDailyGoal
            }
            showValidation(validation)
        }
    }

    fun onConfirmPlan() {
        _uiState.update { state ->
            if (state.plan == null) state else state.copy(isCompleted = true)
        }
    }

    private fun showValidation(message: OnboardingValidationMessage) {
        _uiState.update {
            it.copy(plan = null, validationMessage = message, isCompleted = false)
        }
    }
}
