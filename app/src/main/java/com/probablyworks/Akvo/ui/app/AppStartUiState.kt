package com.probablyworks.Akvo.ui.app

import com.probablyworks.Akvo.domain.model.HydrationSettings

sealed interface AppStartUiState {
    data object Loading : AppStartUiState
    data object NeedsOnboarding : AppStartUiState
    data class Ready(val settings: HydrationSettings) : AppStartUiState
}
