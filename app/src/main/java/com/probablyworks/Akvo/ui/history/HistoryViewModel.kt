package com.probablyworks.Akvo.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.probablyworks.Akvo.application.DayInstantRange
import com.probablyworks.Akvo.domain.model.HydrationEntry
import com.probablyworks.Akvo.domain.repository.HydrationRepository
import com.probablyworks.Akvo.domain.service.Clock
import com.probablyworks.Akvo.domain.service.TimeZoneProvider
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val hydrationRepository: HydrationRepository,
    private val clock: Clock,
    timeZoneProvider: TimeZoneProvider,
) : ViewModel() {
    private val zoneId: ZoneId = timeZoneProvider.currentZoneId()
    private val selectedDate = MutableStateFlow(currentDate())
    private val interaction = MutableStateFlow(HistoryInteraction())

    private val entriesForSelectedDate = selectedDate.flatMapLatest { date ->
        val range = DayInstantRange.forDate(date, zoneId)
        hydrationRepository.observeEntriesBetween(range.startInclusive, range.endExclusive)
    }

    val uiState: StateFlow<HistoryUiState> = combine(
        selectedDate,
        entriesForSelectedDate,
        interaction,
    ) { date, entries, interaction ->
        HistoryUiState.Ready(
            selectedDate = date,
            zoneId = zoneId,
            isToday = date == currentDate(),
            totalConsumedMl = entries.sumOf { it.amountMl.toLong() },
            entries = entries.sortedByDescending(HydrationEntry::consumedAt),
            pendingDelete = interaction.pendingDelete,
            isDeleting = interaction.isDeleting,
            error = interaction.error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = HistoryUiState.Loading,
    )

    fun onPreviousDay() {
        selectedDate.update { it.minusDays(1) }
        clearTransientState()
    }

    fun onNextDay() {
        selectedDate.update { date ->
            date.plusDays(1).coerceAtMost(currentDate())
        }
        clearTransientState()
    }

    fun onDateSelected(date: LocalDate) {
        selectedDate.value = date.coerceAtMost(currentDate())
        clearTransientState()
    }

    fun requestDelete(id: UUID) {
        val entry = (uiState.value as? HistoryUiState.Ready)
            ?.entries
            ?.firstOrNull { it.id == id }
            ?: return
        interaction.update { it.copy(pendingDelete = entry, error = null) }
    }

    fun dismissDelete() {
        if (interaction.value.isDeleting) return
        interaction.update { it.copy(pendingDelete = null) }
    }

    fun confirmDelete() {
        val entry = interaction.value.pendingDelete ?: return
        if (interaction.value.isDeleting) return
        interaction.update { it.copy(isDeleting = true, error = null) }
        viewModelScope.launch {
            try {
                hydrationRepository.deleteEntry(entry.id)
                interaction.update { it.copy(pendingDelete = null) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                interaction.update {
                    it.copy(
                        pendingDelete = null,
                        error = HistoryUiError.DeleteFailed,
                    )
                }
            } finally {
                interaction.update { it.copy(isDeleting = false) }
            }
        }
    }

    fun dismissError() {
        interaction.update { it.copy(error = null) }
    }

    private fun clearTransientState() {
        interaction.value = HistoryInteraction()
    }

    private fun currentDate(): LocalDate = clock.now().atZone(zoneId).toLocalDate()

    private data class HistoryInteraction(
        val pendingDelete: HydrationEntry? = null,
        val isDeleting: Boolean = false,
        val error: HistoryUiError? = null,
    )
}

private fun LocalDate.coerceAtMost(maximum: LocalDate): LocalDate =
    if (this > maximum) maximum else this
