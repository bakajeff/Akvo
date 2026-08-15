package com.probablyworks.Akvo.ui.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.probablyworks.Akvo.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class RootViewModel(
    settingsRepository: SettingsRepository,
) : ViewModel() {
    val uiState: StateFlow<AppStartUiState> = settingsRepository.observeSettings()
        .map { settings ->
            if (settings == null) {
                AppStartUiState.NeedsOnboarding
            } else {
                AppStartUiState.Ready(settings)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = AppStartUiState.Loading,
        )
}
