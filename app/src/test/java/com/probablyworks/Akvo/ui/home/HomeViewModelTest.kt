package com.probablyworks.Akvo.ui.home

import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.domain.service.BalancedHydrationPlanningEngine
import com.probablyworks.Akvo.testutil.FakeSettingsRepository
import com.probablyworks.Akvo.testutil.MainDispatcherRule
import java.time.LocalTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `state starts loading`() = runTest {
        val viewModel = createViewModel(FakeSettingsRepository(validSettings()))

        assertEquals(HomeUiState.Loading, viewModel.uiState.value)
    }

    @Test
    fun `loaded settings produce recalculated plan`() = runTest {
        val settings = validSettings()
        val viewModel = createViewModel(FakeSettingsRepository(settings))

        runCurrent()

        val state = viewModel.uiState.value
        assertTrue(state is HomeUiState.Ready)
        state as HomeUiState.Ready
        assertEquals(settings, state.settings)
        assertEquals(2400, state.plan.dailyGoalMl)
        assertEquals(8, state.plan.doseCount)
        assertEquals(300, state.plan.suggestedDoseMl)
    }

    @Test
    fun `updated settings refresh home state`() = runTest {
        val repository = FakeSettingsRepository(validSettings())
        val viewModel = createViewModel(repository)
        runCurrent()

        val updated = HydrationSettings(
            dailyGoalMl = 2500,
            routineStart = LocalTime.of(7, 30),
            routineEnd = LocalTime.of(22, 30),
        )
        repository.emit(updated)
        runCurrent()

        val state = viewModel.uiState.value as HomeUiState.Ready
        assertEquals(updated, state.settings)
        assertEquals(2500, state.plan.dailyGoalMl)
    }

    private fun createViewModel(repository: FakeSettingsRepository) = HomeViewModel(
        settingsRepository = repository,
        hydrationPlanningEngine = BalancedHydrationPlanningEngine(),
    )

    private fun validSettings() = HydrationSettings(
        dailyGoalMl = 2400,
        routineStart = LocalTime.of(7, 0),
        routineEnd = LocalTime.of(23, 0),
    )
}
