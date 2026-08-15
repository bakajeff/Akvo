package com.probablyworks.Akvo.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.probablyworks.Akvo.domain.repository.SettingsRepository
import com.probablyworks.Akvo.domain.service.HydrationPlanningEngine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class HomeViewModel(
    settingsRepository: SettingsRepository,
    hydrationPlanningEngine: HydrationPlanningEngine,
) : ViewModel() {
    val uiState: StateFlow<HomeUiState> = settingsRepository.observeSettings()
        .map { settings ->
            if (settings == null) {
                HomeUiState.Loading
            } else {
                HomeUiState.Ready(
                    settings = settings,
                    plan = hydrationPlanningEngine.createPlan(settings),
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = HomeUiState.Loading,
        )
}
