package com.probablyworks.Akvo.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.probablyworks.Akvo.application.ReminderSchedulingException
import com.probablyworks.Akvo.domain.model.HydrationPlan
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

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val hydrationPlanningEngine: HydrationPlanningEngine,
) : ViewModel() {
    private val _uiState = MutableStateFlow<SettingsUiState>(SettingsUiState.Loading)
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private var persistedSettings: HydrationSettings? = null

    init {
        viewModelScope.launch {
            try {
                settingsRepository.observeSettings().collect { settings ->
                    settings ?: return@collect
                    val current = _uiState.value
                    val canRefreshDraft = current !is SettingsUiState.Ready ||
                        (!current.hasUnsavedChanges && !current.isSaving)
                    if (canRefreshDraft && settings != persistedSettings) {
                        persistedSettings = settings
                        _uiState.value = settings.toReadyState()
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                _uiState.value = SettingsUiState.LoadFailed
            }
        }
    }

    fun onDailyGoalChanged(input: String) {
        if (input.isNotEmpty() && !input.all(Char::isDigit)) return
        updateDraft { copy(dailyGoalInput = input) }
    }

    fun onRoutineStartChanged(time: LocalTime) {
        updateDraft { copy(routineStart = time) }
    }

    fun onRoutineEndChanged(time: LocalTime) {
        updateDraft { copy(routineEnd = time) }
    }

    fun onNotificationsEnabledChanged(enabled: Boolean) {
        updateDraft { copy(notificationsEnabled = enabled) }
    }

    fun onSaveRequested(notificationPermissionGranted: Boolean) {
        val current = _uiState.value as? SettingsUiState.Ready ?: return
        if (current.isSaving) return
        val validated = validate(current) ?: return
        if (!current.hasUnsavedChanges) {
            _uiState.updateReady { copy(feedback = SettingsFeedback.Saved) }
            return
        }
        if (validated.settings.notificationsEnabled && !notificationPermissionGranted) {
            _uiState.updateReady {
                copy(
                    feedback = null,
                    requiresNotificationPermission = true,
                )
            }
            return
        }
        save(validated.settings, validated.plan)
    }

    fun onPermissionRequestStarted() {
        _uiState.updateReady { copy(requiresNotificationPermission = false) }
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        if (granted) {
            onSaveRequested(notificationPermissionGranted = true)
        } else {
            _uiState.updateReady {
                copy(feedback = SettingsFeedback.NotificationPermissionRequired)
            }
        }
    }

    fun requestBack(): Boolean {
        val current = _uiState.value as? SettingsUiState.Ready ?: return true
        if (!current.hasUnsavedChanges) return true
        _uiState.updateReady { copy(showDiscardDialog = true) }
        return false
    }

    fun continueEditing() {
        _uiState.updateReady { copy(showDiscardDialog = false) }
    }

    fun discardChanges() {
        val persisted = persistedSettings ?: return
        _uiState.value = persisted.toReadyState()
    }

    fun dismissFeedback() {
        _uiState.updateReady { copy(feedback = null) }
    }

    private fun save(settings: HydrationSettings, plan: HydrationPlan) {
        _uiState.updateReady {
            copy(isSaving = true, validation = null, feedback = null)
        }
        viewModelScope.launch {
            try {
                settingsRepository.saveSettings(settings)
                persistedSettings = settings
                _uiState.value = settings.toReadyState(
                    plan = plan,
                    feedback = SettingsFeedback.Saved,
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: ReminderSchedulingException) {
                val persistedWithoutReminders = settings.copy(notificationsEnabled = false)
                persistedSettings = persistedWithoutReminders
                _uiState.value = persistedWithoutReminders.toReadyState(
                    feedback = SettingsFeedback.RemindersUpdateFailed,
                )
            } catch (_: Exception) {
                _uiState.updateReady {
                    copy(isSaving = false, feedback = SettingsFeedback.SaveFailed)
                }
            }
        }
    }

    private fun validate(state: SettingsUiState.Ready): ValidatedDraft? {
        val goal = state.dailyGoalInput.toIntOrNull()
        if (goal == null) {
            _uiState.updateReady {
                copy(validation = SettingsValidation.InvalidDailyGoal, feedback = null, plan = null)
            }
            return null
        }
        val settings = HydrationSettings(
            dailyGoalMl = goal,
            routineStart = state.routineStart,
            routineEnd = state.routineEnd,
            notificationsEnabled = state.notificationsEnabled,
        )
        return try {
            ValidatedDraft(settings, hydrationPlanningEngine.createPlan(settings))
        } catch (_: InvalidHydrationSettingsException) {
            val validation = if (state.routineStart >= state.routineEnd) {
                SettingsValidation.InvalidRoutine
            } else {
                SettingsValidation.InvalidDailyGoal
            }
            _uiState.updateReady {
                copy(validation = validation, feedback = null, plan = null)
            }
            null
        }
    }

    private fun updateDraft(transform: SettingsUiState.Ready.() -> SettingsUiState.Ready) {
        val current = _uiState.value as? SettingsUiState.Ready ?: return
        if (current.isSaving) return
        val changed = current.transform().copy(
            validation = null,
            feedback = null,
            requiresNotificationPermission = false,
        )
        val persisted = persistedSettings ?: return
        _uiState.value = changed.copy(
            plan = previewPlan(changed),
            hasUnsavedChanges = changed.differsFrom(persisted),
        )
    }

    private fun previewPlan(state: SettingsUiState.Ready): HydrationPlan? {
        val settings = state.toSettingsOrNull() ?: return null
        return try {
            hydrationPlanningEngine.createPlan(settings)
        } catch (_: InvalidHydrationSettingsException) {
            null
        }
    }

    private fun HydrationSettings.toReadyState(
        plan: HydrationPlan = hydrationPlanningEngine.createPlan(this),
        feedback: SettingsFeedback? = null,
    ) = SettingsUiState.Ready(
        dailyGoalInput = dailyGoalMl.toString(),
        routineStart = routineStart,
        routineEnd = routineEnd,
        notificationsEnabled = notificationsEnabled,
        plan = plan,
        hasUnsavedChanges = false,
        isSaving = false,
        validation = null,
        feedback = feedback,
        requiresNotificationPermission = false,
        showDiscardDialog = false,
    )

    private fun SettingsUiState.Ready.toSettingsOrNull(): HydrationSettings? = HydrationSettings(
        dailyGoalMl = dailyGoalInput.toIntOrNull() ?: return null,
        routineStart = routineStart,
        routineEnd = routineEnd,
        notificationsEnabled = notificationsEnabled,
    )

    private fun SettingsUiState.Ready.differsFrom(settings: HydrationSettings): Boolean =
        dailyGoalInput != settings.dailyGoalMl.toString() ||
            routineStart != settings.routineStart ||
            routineEnd != settings.routineEnd ||
            notificationsEnabled != settings.notificationsEnabled

    private inline fun MutableStateFlow<SettingsUiState>.updateReady(
        transform: SettingsUiState.Ready.() -> SettingsUiState.Ready,
    ) {
        update { state ->
            if (state is SettingsUiState.Ready) state.transform() else state
        }
    }

    private data class ValidatedDraft(
        val settings: HydrationSettings,
        val plan: HydrationPlan,
    )
}
