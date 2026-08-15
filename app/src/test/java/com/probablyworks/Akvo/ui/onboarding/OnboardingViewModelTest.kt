package com.probablyworks.Akvo.ui.onboarding

import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.domain.service.BalancedHydrationPlanningEngine
import com.probablyworks.Akvo.testutil.FakeSettingsRepository
import com.probablyworks.Akvo.testutil.MainDispatcherRule
import java.io.IOException
import java.time.LocalTime
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var settingsRepository: FakeSettingsRepository
    private lateinit var viewModel: OnboardingViewModel

    @Before
    fun setUp() {
        settingsRepository = FakeSettingsRepository()
        viewModel = OnboardingViewModel(
            hydrationPlanningEngine = BalancedHydrationPlanningEngine(),
            settingsRepository = settingsRepository,
        )
    }

    @Test
    fun `initial state has empty goal and explicit routine defaults`() {
        assertEquals(OnboardingUiState(), viewModel.uiState.value)
    }

    @Test
    fun `daily goal accepts only digits or empty input`() {
        viewModel.onDailyGoalChanged("2400")
        viewModel.onDailyGoalChanged("2400 ml")

        assertEquals("2400", viewModel.uiState.value.dailyGoalInput)

        viewModel.onDailyGoalChanged("")
        assertEquals("", viewModel.uiState.value.dailyGoalInput)
    }

    @Test
    fun `empty and out of range integer inputs show friendly goal validation`() {
        listOf("", "9999999999", "0", "3").forEach { input ->
            viewModel.onDailyGoalChanged(input)
            viewModel.onGeneratePlan()

            assertEquals(
                OnboardingValidationMessage.InvalidDailyGoal,
                viewModel.uiState.value.validationMessage,
            )
            assertNull(viewModel.uiState.value.plan)
        }
    }

    @Test
    fun `valid settings generate plan and clear validation`() {
        generateValidPlan()

        val state = viewModel.uiState.value
        assertNull(state.validationMessage)
        assertEquals(2400, state.plan?.dailyGoalMl)
        assertEquals(8, state.plan?.doseCount)
        assertEquals(300, state.plan?.suggestedDoseMl)
    }

    @Test
    fun `routine ending at or before start shows friendly routine validation`() {
        viewModel.onDailyGoalChanged("2400")
        listOf(LocalTime.of(7, 0), LocalTime.of(6, 59)).forEach { end ->
            viewModel.onRoutineEndChanged(end)
            viewModel.onGeneratePlan()

            assertEquals(
                OnboardingValidationMessage.InvalidRoutine,
                viewModel.uiState.value.validationMessage,
            )
            assertNull(viewModel.uiState.value.plan)
        }
    }

    @Test
    fun `changing input after preview invalidates previous plan and error`() {
        generateValidPlan()
        assertTrue(viewModel.uiState.value.plan != null)

        viewModel.onDailyGoalChanged("2500")

        assertNull(viewModel.uiState.value.plan)
        assertNull(viewModel.uiState.value.validationMessage)
        assertFalse(viewModel.uiState.value.isCompleted)
    }

    @Test
    fun `confirmation without plan does not save`() = runTest {
        viewModel.onConfirmPlan()
        runCurrent()

        assertEquals(0, settingsRepository.saveAttempts)
        assertFalse(viewModel.uiState.value.isCompleted)
    }

    @Test
    fun `valid confirmation saves exact settings before completion`() = runTest {
        generateValidPlan()

        viewModel.onConfirmPlan()
        runCurrent()

        assertEquals(
            listOf(
                HydrationSettings(
                    dailyGoalMl = 2400,
                    routineStart = LocalTime.of(7, 0),
                    routineEnd = LocalTime.of(23, 0),
                ),
            ),
            settingsRepository.savedSettings,
        )
        assertTrue(viewModel.uiState.value.isCompleted)
        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun `confirmation exposes saving state and prevents duplicate submits`() = runTest {
        val saveGate = CompletableDeferred<Unit>()
        settingsRepository.saveGate = saveGate
        generateValidPlan()

        viewModel.onConfirmPlan()
        viewModel.onConfirmPlan()
        runCurrent()

        assertTrue(viewModel.uiState.value.isSaving)
        assertFalse(viewModel.uiState.value.isCompleted)
        assertEquals(1, settingsRepository.saveAttempts)

        saveGate.complete(Unit)
        runCurrent()
        assertFalse(viewModel.uiState.value.isSaving)
        assertTrue(viewModel.uiState.value.isCompleted)
    }

    @Test
    fun `save failure keeps plan and retry can complete`() = runTest {
        settingsRepository.saveError = IOException("Test failure")
        generateValidPlan()

        viewModel.onConfirmPlan()
        runCurrent()

        assertFalse(viewModel.uiState.value.isCompleted)
        assertFalse(viewModel.uiState.value.isSaving)
        assertTrue(viewModel.uiState.value.plan != null)
        assertEquals(
            OnboardingValidationMessage.SaveFailed,
            viewModel.uiState.value.validationMessage,
        )

        settingsRepository.saveError = null
        viewModel.onConfirmPlan()
        runCurrent()

        assertEquals(2, settingsRepository.saveAttempts)
        assertTrue(viewModel.uiState.value.isCompleted)
        assertNull(viewModel.uiState.value.validationMessage)
    }

    @Test
    fun `repeated generation keeps state deterministic`() {
        viewModel.onDailyGoalChanged("3333")
        viewModel.onGeneratePlan()
        val firstState = viewModel.uiState.value

        repeat(10) {
            viewModel.onGeneratePlan()
            assertEquals(firstState, viewModel.uiState.value)
        }
    }

    private fun generateValidPlan() {
        viewModel.onDailyGoalChanged("2400")
        viewModel.onGeneratePlan()
    }
}
