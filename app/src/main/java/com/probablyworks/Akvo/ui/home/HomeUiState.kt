package com.probablyworks.Akvo.ui.home

import com.probablyworks.Akvo.domain.model.HydrationPlan
import com.probablyworks.Akvo.domain.model.HydrationSettings

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Ready(
        val settings: HydrationSettings,
        val plan: HydrationPlan,
    ) : HomeUiState
}
