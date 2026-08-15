package com.probablyworks.Akvo.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.probablyworks.Akvo.application.AddHydrationEntry
import com.probablyworks.Akvo.application.DayInstantRange
import com.probablyworks.Akvo.domain.model.HydrationEntry
import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.domain.repository.HydrationRepository
import com.probablyworks.Akvo.domain.repository.SettingsRepository
import com.probablyworks.Akvo.domain.service.Clock
import com.probablyworks.Akvo.domain.service.HydrationPlanningEngine
import com.probablyworks.Akvo.domain.service.TimeZoneProvider
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    settingsRepository: SettingsRepository,
    private val hydrationRepository: HydrationRepository,
    private val hydrationPlanningEngine: HydrationPlanningEngine,
    private val addHydrationEntry: AddHydrationEntry,
    private val clock: Clock,
    private val timeZoneProvider: TimeZoneProvider,
) : ViewModel() {
    private val dayContext = MutableStateFlow(currentDayContext())
    private val activeAdds = MutableStateFlow(0)
    private val addError = MutableStateFlow(false)

    private val hydrationForDay = dayContext.flatMapLatest { context ->
        val range = DayInstantRange.forDate(context.date, context.zoneId)
        hydrationRepository.observeEntriesBetween(range.startInclusive, range.endExclusive)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        settingsRepository.observeSettings(),
        hydrationForDay,
        dayContext,
        activeAdds,
        addError,
    ) { settings, entries, context, activeAddCount, hasAddError ->
        if (settings == null) {
            HomeUiState.Loading
        } else {
            readyState(settings, entries, context, activeAddCount > 0, hasAddError)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = HomeUiState.Loading,
    )

    fun refreshCurrentDay() {
        dayContext.value = currentDayContext()
    }

    fun addWater(amountMl: Int) {
        refreshCurrentDay()
        addError.value = false
        activeAdds.update { it + 1 }
        viewModelScope.launch {
            try {
                addHydrationEntry(amountMl)
                refreshCurrentDay()
            } catch (_: Exception) {
                addError.value = true
            } finally {
                activeAdds.update { (it - 1).coerceAtLeast(0) }
            }
        }
    }

    fun dismissAddError() {
        addError.value = false
    }

    private fun currentDayContext(): DayContext {
        val zoneId = timeZoneProvider.currentZoneId()
        return DayContext(
            date = clock.now().atZone(zoneId).toLocalDate(),
            zoneId = zoneId,
        )
    }

    private fun readyState(
        settings: HydrationSettings,
        entries: List<HydrationEntry>,
        context: DayContext,
        isAdding: Boolean,
        addError: Boolean,
    ): HomeUiState.Ready {
        val plan = hydrationPlanningEngine.createPlan(settings)
        val consumed = entries.sumOf { it.amountMl.toLong() }
        val goal = settings.dailyGoalMl.toLong()
        val progress = (consumed.toDouble() / goal).toFloat()
        return HomeUiState.Ready(
            settings = settings,
            plan = plan,
            date = context.date,
            zoneId = context.zoneId,
            entries = entries,
            consumedTodayMl = consumed,
            remainingMl = (goal - consumed).coerceAtLeast(0),
            progress = progress,
            visualProgress = progress.coerceIn(0f, 1f),
            quickAmountsMl = listOf(150, plan.suggestedDoseMl, 500).distinct(),
            isAdding = isAdding,
            addError = addError,
        )
    }

    private data class DayContext(val date: LocalDate, val zoneId: ZoneId)
}
