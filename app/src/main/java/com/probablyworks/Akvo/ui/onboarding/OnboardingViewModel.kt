package com.probablyworks.Akvo.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.domain.repository.SettingsRepository
import com.probablyworks.Akvo.domain.service.HydrationPlanningEngine
import com.probablyworks.Akvo.domain.service.InvalidHydrationSettingsException
import java.time.LocalTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class OnboardingViewModel(
    private val hydrationPlanningEngine: HydrationPlanningEngine,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun onDailyGoalChanged(input: String) {
        if (_uiState.value.isSaving) return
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
        if (_uiState.value.isSaving) return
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
        if (_uiState.value.isSaving) return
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
        if (currentState.isSaving) return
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
        val currentState = _uiState.value
        if (currentState.plan == null || currentState.isSaving) return
        val dailyGoalMl = currentState.dailyGoalInput.toIntOrNull() ?: return
        val settings = HydrationSettings(
            dailyGoalMl = dailyGoalMl,
            routineStart = currentState.routineStart,
            routineEnd = currentState.routineEnd,
        )

        _uiState.update { it.copy(isSaving = true, validationMessage = null) }
        viewModelScope.launch {
            try {
                settingsRepository.saveSettings(settings)
                _uiState.update {
                    it.copy(isSaving = false, isCompleted = true, validationMessage = null)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        isCompleted = false,
                        validationMessage = OnboardingValidationMessage.SaveFailed,
                    )
                }
            }
        }
    }

    private fun showValidation(message: OnboardingValidationMessage) {
        _uiState.update {
            it.copy(plan = null, validationMessage = message, isCompleted = false)
        }
    }
}
