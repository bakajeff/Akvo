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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val settingsRepository: SettingsRepository,
    private val hydrationRepository: HydrationRepository,
    private val hydrationPlanningEngine: HydrationPlanningEngine,
    private val addHydrationEntry: AddHydrationEntry,
    private val clock: Clock,
    private val timeZoneProvider: TimeZoneProvider,
) : ViewModel() {
    private val dayContext = MutableStateFlow(currentDayContext())
    private val interactionState = MutableStateFlow(HomeInteractionState())

    private val hydrationForDay = dayContext.flatMapLatest { context ->
        val range = DayInstantRange.forDate(context.date, context.zoneId)
        hydrationRepository.observeEntriesBetween(range.startInclusive, range.endExclusive)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        settingsRepository.observeSettings(),
        hydrationForDay,
        dayContext,
        interactionState,
    ) { settings, entries, context, interaction ->
        if (settings == null) {
            HomeUiState.Loading
        } else {
            readyState(settings, entries, context, interaction)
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
        interactionState.update { it.copy(activeAdds = it.activeAdds + 1, addError = false) }
        viewModelScope.launch {
            try {
                addHydrationEntry(amountMl)
                refreshCurrentDay()
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                interactionState.update { it.copy(addError = true) }
            } finally {
                interactionState.update { it.copy(activeAdds = (it.activeAdds - 1).coerceAtLeast(0)) }
            }
        }
    }

    fun dismissAddError() {
        interactionState.update { it.copy(addError = false) }
    }

    fun onNotificationPermissionChecked(granted: Boolean) {
        interactionState.update { it.copy(notificationPermissionGranted = granted) }
        if (!granted) {
            viewModelScope.launch {
                if (settingsRepository.observeSettings().first()?.notificationsEnabled == true) {
                    setRemindersEnabled(false)
                }
            }
        }
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        interactionState.update {
            it.copy(
                notificationPermissionGranted = granted,
                reminderError = if (granted) null else ReminderUiError.PermissionRequired,
            )
        }
        if (granted) setRemindersEnabled(true)
    }

    fun setRemindersEnabled(enabled: Boolean) {
        val interaction = interactionState.value
        if (interaction.isUpdatingReminders) return
        if (enabled && !interaction.notificationPermissionGranted) {
            interactionState.update { it.copy(reminderError = ReminderUiError.PermissionRequired) }
            return
        }
        interactionState.update { it.copy(isUpdatingReminders = true, reminderError = null) }
        viewModelScope.launch {
            try {
                settingsRepository.setNotificationsEnabled(enabled)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                interactionState.update { it.copy(reminderError = ReminderUiError.UpdateFailed) }
            } finally {
                interactionState.update { it.copy(isUpdatingReminders = false) }
            }
        }
    }

    fun dismissReminderError() {
        interactionState.update { it.copy(reminderError = null) }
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
        interaction: HomeInteractionState,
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
            isAdding = interaction.activeAdds > 0,
            addError = interaction.addError,
            notificationPermissionGranted = interaction.notificationPermissionGranted,
            isUpdatingReminders = interaction.isUpdatingReminders,
            reminderError = interaction.reminderError,
        )
    }

    private data class DayContext(val date: LocalDate, val zoneId: ZoneId)

    private data class HomeInteractionState(
        val activeAdds: Int = 0,
        val addError: Boolean = false,
        val notificationPermissionGranted: Boolean = false,
        val isUpdatingReminders: Boolean = false,
        val reminderError: ReminderUiError? = null,
    )
}
