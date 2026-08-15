package com.probablyworks.Akvo.ui.app

import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.testutil.FakeSettingsRepository
import com.probablyworks.Akvo.testutil.MainDispatcherRule
import java.time.LocalTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RootViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `state is loading before repository emits`() = runTest {
        val viewModel = RootViewModel(FakeSettingsRepository())

        assertEquals(AppStartUiState.Loading, viewModel.uiState.value)
    }

    @Test
    fun `missing settings require onboarding`() = runTest {
        val viewModel = RootViewModel(FakeSettingsRepository())

        runCurrent()

        assertEquals(AppStartUiState.NeedsOnboarding, viewModel.uiState.value)
    }

    @Test
    fun `persisted settings make app ready`() = runTest {
        val settings = validSettings()
        val viewModel = RootViewModel(FakeSettingsRepository(settings))

        runCurrent()

        assertEquals(AppStartUiState.Ready(settings), viewModel.uiState.value)
    }

    @Test
    fun `saving onboarding settings automatically makes app ready`() = runTest {
        val repository = FakeSettingsRepository()
        val viewModel = RootViewModel(repository)
        runCurrent()
        assertEquals(AppStartUiState.NeedsOnboarding, viewModel.uiState.value)

        val settings = validSettings()
        repository.emit(settings)
        runCurrent()

        assertEquals(AppStartUiState.Ready(settings), viewModel.uiState.value)
    }

    private fun validSettings() = HydrationSettings(
        dailyGoalMl = 2400,
        routineStart = LocalTime.of(7, 0),
        routineEnd = LocalTime.of(23, 0),
    )
}
