package com.probablyworks.Akvo.ui.onboarding

import com.probablyworks.Akvo.domain.service.BalancedHydrationPlanningEngine
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingViewModelTest {
    private val viewModel = OnboardingViewModel(BalancedHydrationPlanningEngine())

    @Test
    fun `initial state has empty goal and explicit routine defaults`() {
        assertEquals(
            OnboardingUiState(
                dailyGoalInput = "",
                routineStart = LocalTime.of(7, 0),
                routineEnd = LocalTime.of(23, 0),
                plan = null,
                validationMessage = null,
                isCompleted = false,
            ),
            viewModel.uiState.value,
        )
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
        viewModel.onDailyGoalChanged("2400")

        viewModel.onGeneratePlan()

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
        viewModel.onDailyGoalChanged("2400")
        viewModel.onGeneratePlan()
        assertTrue(viewModel.uiState.value.plan != null)

        viewModel.onDailyGoalChanged("2500")

        assertNull(viewModel.uiState.value.plan)
        assertNull(viewModel.uiState.value.validationMessage)
        assertFalse(viewModel.uiState.value.isCompleted)
    }

    @Test
    fun `confirmation is ignored without a valid plan`() {
        viewModel.onConfirmPlan()

        assertFalse(viewModel.uiState.value.isCompleted)
    }

    @Test
    fun `valid plan can complete onboarding`() {
        viewModel.onDailyGoalChanged("2400")
        viewModel.onGeneratePlan()

        viewModel.onConfirmPlan()

        assertTrue(viewModel.uiState.value.isCompleted)
        assertTrue(viewModel.uiState.value.plan != null)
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
}
