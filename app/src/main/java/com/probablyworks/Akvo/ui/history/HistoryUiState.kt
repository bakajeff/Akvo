package com.probablyworks.Akvo.ui.history

import com.probablyworks.Akvo.domain.model.HydrationEntry
import java.time.LocalDate
import java.time.ZoneId

sealed interface HistoryUiState {
    data object Loading : HistoryUiState

    data class Ready(
        val selectedDate: LocalDate,
        val zoneId: ZoneId,
        val isToday: Boolean,
        val totalConsumedMl: Long,
        val entries: List<HydrationEntry>,
        val pendingDelete: HydrationEntry?,
        val isDeleting: Boolean,
        val error: HistoryUiError?,
    ) : HistoryUiState
}

enum class HistoryUiError {
    DeleteFailed,
}
