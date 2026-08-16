package com.probablyworks.Akvo.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.probablyworks.Akvo.R
import com.probablyworks.Akvo.domain.model.HydrationPlan
import com.probablyworks.Akvo.domain.model.HydrationReminder
import com.probablyworks.Akvo.domain.repository.SettingsRepository
import com.probablyworks.Akvo.domain.service.HydrationPlanningEngine
import com.probablyworks.Akvo.ui.design.DailyGoalField
import com.probablyworks.Akvo.ui.design.HydrationPlanSummary
import com.probablyworks.Akvo.ui.design.RoutineFields
import com.probablyworks.Akvo.ui.design.WaterFeedbackCard
import com.probablyworks.Akvo.ui.design.WaterPrimaryButton
import com.probablyworks.Akvo.ui.design.WaterSection
import com.probablyworks.Akvo.ui.design.WaterSpacing
import com.probablyworks.Akvo.ui.design.WaterTheme
import com.probablyworks.Akvo.ui.design.WaterTimePickerDialog
import java.time.Duration
import java.time.LocalTime

@Composable
fun OnboardingRoute(
    hydrationPlanningEngine: HydrationPlanningEngine,
    settingsRepository: SettingsRepository,
    modifier: Modifier = Modifier,
) {
    val viewModel: OnboardingViewModel = viewModel {
        OnboardingViewModel(hydrationPlanningEngine, settingsRepository)
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    OnboardingScreen(
        state = state,
        onDailyGoalChanged = viewModel::onDailyGoalChanged,
        onRoutineStartChanged = viewModel::onRoutineStartChanged,
        onRoutineEndChanged = viewModel::onRoutineEndChanged,
        onGeneratePlan = viewModel::onGeneratePlan,
        onConfirmPlan = viewModel::onConfirmPlan,
        modifier = modifier,
    )
}

@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    onDailyGoalChanged: (String) -> Unit,
    onRoutineStartChanged: (LocalTime) -> Unit,
    onRoutineEndChanged: (LocalTime) -> Unit,
    onGeneratePlan: () -> Unit,
    onConfirmPlan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.isCompleted) {
        CompletedContent(modifier = modifier)
        return
    }

    var timeFieldBeingEdited by remember { mutableStateOf<TimeField?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(WaterSpacing.ExtraLarge),
        ) {
            item {
                Header()
            }
            item {
                WaterSection {
                    DailyGoalField(
                        value = state.dailyGoalInput,
                        isError = state.validationMessage == OnboardingValidationMessage.InvalidDailyGoal,
                        enabled = !state.isSaving,
                        onValueChanged = onDailyGoalChanged,
                    )
                }
            }
            item {
                WaterSection {
                    RoutineFields(
                        start = state.routineStart,
                        end = state.routineEnd,
                        enabled = !state.isSaving,
                        onEditStart = { timeFieldBeingEdited = TimeField.Start },
                        onEditEnd = { timeFieldBeingEdited = TimeField.End },
                    )
                }
            }
            state.validationMessage?.let { validation ->
                item {
                    WaterFeedbackCard(message = validationText(validation))
                }
            }
            item {
                WaterPrimaryButton(
                    text = stringResource(R.string.generate_plan),
                    onClick = onGeneratePlan,
                    enabled = !state.isSaving,
                )
            }
            state.plan?.let { plan ->
                item {
                    HydrationPlanSummary(plan = plan)
                }
                item {
                    WaterPrimaryButton(
                        text = stringResource(R.string.confirm_plan),
                        onClick = onConfirmPlan,
                        enabled = !state.isSaving,
                        loading = state.isSaving,
                    )
                }
            }
        }
    }

    timeFieldBeingEdited?.let { field ->
        val isStart = field == TimeField.Start
        WaterTimePickerDialog(
            title = stringResource(if (isStart) R.string.routine_start else R.string.routine_end),
            initialTime = if (isStart) state.routineStart else state.routineEnd,
            confirmLabel = stringResource(R.string.time_picker_confirm),
            dismissLabel = stringResource(R.string.time_picker_cancel),
            onConfirm = { selectedTime ->
                if (isStart) onRoutineStartChanged(selectedTime) else onRoutineEndChanged(selectedTime)
                timeFieldBeingEdited = null
            },
            onDismiss = { timeFieldBeingEdited = null },
        )
    }
}

@Composable
private fun Header() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.onboarding_title),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = stringResource(R.string.onboarding_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CompletedContent(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 48.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.completed_title),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.completed_message),
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.completed_support),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun validationText(message: OnboardingValidationMessage): String = when (message) {
    OnboardingValidationMessage.InvalidDailyGoal -> stringResource(R.string.validation_invalid_goal)
    OnboardingValidationMessage.InvalidRoutine -> stringResource(R.string.validation_invalid_routine)
    OnboardingValidationMessage.SaveFailed -> stringResource(R.string.validation_save_failed)
}

private enum class TimeField { Start, End }

@Preview(name = "Initial form", showBackground = true)
@Composable
private fun InitialOnboardingPreview() {
    WaterTheme {
        OnboardingScreen(
            state = OnboardingUiState(),
            onDailyGoalChanged = {},
            onRoutineStartChanged = {},
            onRoutineEndChanged = {},
            onGeneratePlan = {},
            onConfirmPlan = {},
        )
    }
}

@Preview(name = "Plan generated", showBackground = true)
@Composable
private fun PlanOnboardingPreview() {
    WaterTheme {
        OnboardingScreen(
            state = OnboardingUiState(dailyGoalInput = "2400", plan = previewPlan()),
            onDailyGoalChanged = {},
            onRoutineStartChanged = {},
            onRoutineEndChanged = {},
            onGeneratePlan = {},
            onConfirmPlan = {},
        )
    }
}

@Preview(name = "Validation error", showBackground = true)
@Composable
private fun ErrorOnboardingPreview() {
    WaterTheme {
        OnboardingScreen(
            state = OnboardingUiState(validationMessage = OnboardingValidationMessage.InvalidDailyGoal),
            onDailyGoalChanged = {},
            onRoutineStartChanged = {},
            onRoutineEndChanged = {},
            onGeneratePlan = {},
            onConfirmPlan = {},
        )
    }
}

@Preview(name = "Saving settings", showBackground = true)
@Composable
private fun SavingOnboardingPreview() {
    WaterTheme {
        OnboardingScreen(
            state = OnboardingUiState(
                dailyGoalInput = "2400",
                plan = previewPlan(),
                isSaving = true,
            ),
            onDailyGoalChanged = {},
            onRoutineStartChanged = {},
            onRoutineEndChanged = {},
            onGeneratePlan = {},
            onConfirmPlan = {},
        )
    }
}

@Preview(name = "Save error", showBackground = true)
@Composable
private fun SaveErrorOnboardingPreview() {
    WaterTheme {
        OnboardingScreen(
            state = OnboardingUiState(
                dailyGoalInput = "2400",
                plan = previewPlan(),
                validationMessage = OnboardingValidationMessage.SaveFailed,
            ),
            onDailyGoalChanged = {},
            onRoutineStartChanged = {},
            onRoutineEndChanged = {},
            onGeneratePlan = {},
            onConfirmPlan = {},
        )
    }
}

@Preview(name = "Completed", showBackground = true)
@Composable
private fun CompletedOnboardingPreview() {
    WaterTheme {
        OnboardingScreen(
            state = OnboardingUiState(isCompleted = true),
            onDailyGoalChanged = {},
            onRoutineStartChanged = {},
            onRoutineEndChanged = {},
            onGeneratePlan = {},
            onConfirmPlan = {},
        )
    }
}

@Preview(name = "Onboarding dark", showBackground = true)
@Composable
private fun DarkOnboardingPreview() {
    WaterTheme(darkTheme = true) {
        OnboardingScreen(
            state = OnboardingUiState(dailyGoalInput = "2400", plan = previewPlan()),
            onDailyGoalChanged = {},
            onRoutineStartChanged = {},
            onRoutineEndChanged = {},
            onGeneratePlan = {},
            onConfirmPlan = {},
        )
    }
}

private fun previewPlan(): HydrationPlan {
    val times = (7..21 step 2).map { LocalTime.of(it, 0) }
    return HydrationPlan(
        dailyGoalMl = 2400,
        suggestedDoseMl = 300,
        interval = Duration.ofHours(2),
        reminders = times.map { HydrationReminder(time = it, amountMl = 300) },
    )
}
